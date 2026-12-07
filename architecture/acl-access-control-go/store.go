// state.jsonの読み書きと読み込み時の検証
package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"os"
)

const stateFilePath = "state.json"

// 外部からくるデータ用の型
type rawState struct {
	Users []rawUser `json:"users"`
	Files []rawFile `json:"files"`
}

type rawUser struct {
	Name  *string `json:"name"`
	Group *string `json:"group"`
}

type rawPerms struct {
	Read    *bool `json:"read"`
	Write   *bool `json:"write"`
	Execute *bool `json:"execute"`
}

type rawFile struct {
	Name       *string       `json:"name"`
	Owner      *string       `json:"owner"`
	Group      *string       `json:"group"`
	OwnerPerms *rawPerms     `json:"owner_perms"`
	GroupPerms *rawPerms     `json:"group_perms"`
	OtherPerms *rawPerms     `json:"other_perms"`
	ACL        []rawACLEntry `json:"acl"`
}

// 人間が読める文字列で保存し、読み込み時はCLIと同じParse関数で変換するので、不正な値は弾く
type rawACLEntry struct {
	Kind       *string  `json:"kind"`
	Subject    *string  `json:"subject"`
	Effect     *string  `json:"effect"`
	Operations []string `json:"operations"`
}

// 読み込み
// 一度ファイルを読み込むことを行う(もしかしたらのこともあるので一応)
// これは書き込み処理はしない関数
func LoadState() (State, error) {
	data, err := os.ReadFile(stateFilePath)
	if errors.Is(err, os.ErrNotExist) {
		return State{}, nil // これは初期起動
	}
	if err != nil {
		return State{}, fmt.Errorf("cannot read %s: %w", stateFilePath, err)
	}

	var raw rawState
	decoder := json.NewDecoder(bytes.NewReader(data))
	// タイプミスなども無視せずエラーとして弾く
	decoder.DisallowUnknownFields()
	// 型の不一致を弾く
	if err := decoder.Decode(&raw); err != nil {
		return State{}, fmt.Errorf("invalid %s: %w", stateFilePath, err)
	}

	state, err := buildState(raw)
	if err != nil {
		return State{}, fmt.Errorf("invalid %s: %w", stateFilePath, err)
	}
	return state, nil
}

// 生データを検証し、本体のStateに変換
func buildState(raw rawState) (State, error) {
	if raw.Users == nil {
		return State{}, errors.New("missing required field: users")
	}
	if raw.Files == nil {
		return State{}, errors.New("missing required field: files")
	}

	var state State

	// 1回目: userを読む
	for i, ru := range raw.Users {
		name, err := requireString(ru.Name, "name")
		if err != nil {
			return State{}, fmt.Errorf("users[%d]: %w", i, err)
		}
		group, err := requireString(ru.Group, "group")
		if err != nil {
			return State{}, fmt.Errorf("users[%d]: %w", i, err)
		}
		user, err := NewUser(name, group)
		if err != nil {
			return State{}, fmt.Errorf("users[%d]: %w", i, err)
		}
		if err := state.AddUser(user); err != nil {
			return State{}, fmt.Errorf("users[%d]: %w", i, err)
		}
	}

	// 2回目: fileを読む
	for i, rf := range raw.Files {
		file, err := buildFile(&state, rf)
		if err != nil {
			return State{}, fmt.Errorf("files[%d]: %w", i, err)
		}
		if err := state.AddFile(file); err != nil {
			return State{}, fmt.Errorf("files[%d]: %w", i, err)
		}
	}
	return state, nil
}

func buildFile(state *State, rf rawFile) (File, error) {
	name, err := requireString(rf.Name, "name")
	if err != nil {
		return File{}, err
	}
	owner, err := requireString(rf.Owner, "owner")
	if err != nil {
		return File{}, err
	}
	group, err := requireString(rf.Group, "group")
	if err != nil {
		return File{}, err
	}

	file, err := NewFile(name, owner, group)
	if err != nil {
		return File{}, err
	}

	if file.OwnerPerms, err = buildPerms(rf.OwnerPerms, "owner_perms"); err != nil {
		return File{}, err
	}

	if file.GroupPerms, err = buildPerms(rf.GroupPerms, "group_perms"); err != nil {
		return File{}, err
	}

	if file.OtherPerms, err = buildPerms(rf.OtherPerms, "other_perms"); err != nil {
		return File{}, err
	}

	if rf.ACL == nil {
		return File{}, errors.New("missing required field: acl")
	}
	for j, re := range rf.ACL {
		entry, err := buildEntry(re)
		if err != nil {
			return File{}, fmt.Errorf("acl[%d]: %w", j, err)
		}

		if err := state.VaidateTarget(entry.kind, entry.subject); err != nil {
			return File{}, fmt.Errorf("acl[%d]: %w", j, err)
		}
		if err := file.AddACL(entry); err != nil {
			return File{}, fmt.Errorf("acl[%d]: %w", j, err)
		}
	}
	return file, nil
}

// 生のACLエントリを検証して変換する
func buildEntry(re rawACLEntry) (ACLEntry, error) {
	kindStr, err := requireString(re.Kind, "kind")
	if err != nil {
		return ACLEntry{}, err
	}
	subject, err := requireString(re.Subject, "subject")
	if err != nil {
		return ACLEntry{}, err
	}
	effectStr, err := requireString(re.Effect, "effect")
	if err != nil {
		return ACLEntry{}, err
	}
	if re.Operations == nil {
		return ACLEntry{}, errors.New("missing required field: operations")
	}

	kind, err := ParseSubjectKind(kindStr)
	if err != nil {
		return ACLEntry{}, err
	}

	effect, err := ParseEffect(effectStr)
	if err != nil {
		return ACLEntry{}, err
	}
	ops := make([]Operation, 0, len(re.Operations))
	for _, s := range re.Operations {
		op, err := ParseOperation(s)
		if err != nil {
			return ACLEntry{}, err
		}
		ops = append(ops, op)
	}
	return NewACLEntry(kind, subject, effect, ops)
}

func buildPerms(r *rawPerms, field string) (BasePerms, error) {
	if r == nil {
		return BasePerms{}, fmt.Errorf("missing required field: %s", field)
	}
	if r.Read == nil || r.Write == nil || r.Execute == nil {
		return BasePerms{}, fmt.Errorf("%s: read, write and execute are all required", field)
	}
	return BasePerms{Read: *r.Read, Write: *r.Write, Execute: *r.Execute}, nil
}

// ポインタ指定でそもそもとしてファイルにない(nil)ならエラーにする
func requireString(p *string, field string) (string, error) {
	if p == nil {
		return "", fmt.Errorf("missing required field: %s", field)
	}
	return *p, nil
}

// 保存
func SaveState(state State) error {
	raw, err := toRaw(state)
	if err != nil {
		return err
	}
	data, err := json.MarshalIndent(raw, "", " ")
	if err != nil {
		return fmt.Errorf("cannnot encode state: %w", err)
	}
	data = append(data, '\n')
	if err := os.WriteFile(stateFilePath, data, 0o644); err != nil {
		return fmt.Errorf("cannot write %s: %w", stateFilePath, err)
	}
	return nil
}

// 検証済みのStateを保存用の生データ型に変換する
func toRaw(state State) (rawState, error) {
	out := rawState{
		Users: make([]rawUser, 0, len(state.Users)),
		Files: make([]rawFile, 0, len(state.Files)),
	}

	for _, u := range state.Users {
		out.Users = append(out.Users, rawUser{Name: ptr(u.Name), Group: ptr(u.Group)})
	}

	for _, f := range state.Files {
		enrties := make([]rawACLEntry, 0, len(f.ACL))
		for _, e := range f.ACL {
			kindName, err := e.kind.Name()
			if err != nil {
				return rawState{}, err
			}
			effectName, err := e.effect.Name()
			if err != nil {
				return rawState{}, err
			}
			ops := make([]string, 0, len(e.ops))
			for _, op := range e.ops {
				opName, err := op.Name()
				if err != nil {
					return rawState{}, err
				}
				ops = append(ops, opName)
			}
			enrties = append(enrties, rawACLEntry{
				Kind:       ptr(kindName),
				Subject:    ptr(e.subject),
				Effect:     ptr(effectName),
				Operations: ops,
			})
		}

		out.Files = append(out.Files, rawFile{
			Name:       ptr(f.Name),
			Owner:      ptr(f.Owner),
			Group:      ptr(f.Group),
			OwnerPerms: permsToRaw(f.OwnerPerms),
			GroupPerms: permsToRaw(f.GroupPerms),
			OtherPerms: permsToRaw(f.OtherPerms),
			ACL:        enrties,
		})
	}
	return out, nil
}

func permsToRaw(p BasePerms) *rawPerms {
	return &rawPerms{Read: ptr(p.Read), Write: ptr(p.Write), Execute: ptr(p.Execute)}
}

func ptr[T any](v T) *T {
	return &v
}
