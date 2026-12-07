package main

import (
	"errors"
	"fmt"
	"slices"
	"strings"
)

type SubjectKind int

const (
	SubjectUser SubjectKind = iota + 1
	SubjectGroup
)

// Goのswitch文は網羅性を保証しないので、defaultで不明な値に対してはエラーを返すようにする
func (k SubjectKind) Name() (string, error) {
	switch k {
	case SubjectUser:
		return "user", nil
	case SubjectGroup:
		return "group", nil
	default:
		return "", fmt.Errorf("unknown subject kind: %d", int(k))
	}
}

// 入力を独自の型に変換
func ParseSubjectKind(s string) (SubjectKind, error) {
	switch s {
	case "user":
		return SubjectUser, nil
	case "group":
		return SubjectGroup, nil
	default:
		return 0, fmt.Errorf("invalid subject kind %q (use user or group)", s)
	}
}

// ACLの許可か拒否かを表す
type Effect int

const (
	EffectAllow Effect = iota + 1
	EffectDeny
)

func (e Effect) Name() (string, error) {
	switch e {
	case EffectAllow:
		return "allow", nil
	case EffectDeny:
		return "deny", nil
	default:
		return "", fmt.Errorf("unknown effect: %d", int(e))
	}
}

func ParseEffect(s string) (Effect, error) {
	switch s {
	case "allow":
		return EffectAllow, nil
	case "deny":
		return EffectDeny, nil
	default:
		return 0, fmt.Errorf("invalid effect %q (use allow or deny)", s)
	}
}

type Operation int

const (
	OpRead Operation = iota + 1
	OpWrite
	OpExecute
)

func (o Operation) Name() (string, error) {
	switch o {
	case OpRead:
		return "r", nil
	case OpWrite:
		return "w", nil
	case OpExecute:
		return "x", nil
	default:
		return "", fmt.Errorf("unknown operation: %d", int(o))
	}
}

func ParseOperation(s string) (Operation, error) {
	switch s {
	case "r":
		return OpRead, nil
	case "w":
		return OpWrite, nil
	case "x":
		return OpExecute, nil
	default:
		return 0, fmt.Errorf("invalid operation %q (use r, w or x)", s)
	}
}

// "rw"のような文字列を[]Operationに変換する
// 重複等は別の関数でチェックする
func ParseOperations(s string) ([]Operation, error) {
	ops := make([]Operation, 0, len(s))
	for _, ch := range s {
		op, err := ParseOperation(string(ch))
		if err != nil {
			return nil, err
		}
		ops = append(ops, op)
	}
	return ops, nil
}

// 区分は前と同じ
type BaseClass int

const (
	ClassOwner BaseClass = iota + 1
	ClassGroup
	ClassOther
)

func (c BaseClass) Name() (string, error) {
	switch c {
	case ClassOwner:
		return "owner", nil
	case ClassGroup:
		return "group", nil
	case ClassOther:
		return "other", nil
	default:
		return "", fmt.Errorf("unkown base class: %d", int(c))
	}
}

func ParseBaseClass(s string) (BaseClass, error) {
	switch s {
	case "owner":
		return ClassOwner, nil
	case "group":
		return ClassGroup, nil
	case "other":
		return ClassOther, nil
	default:
		return 0, fmt.Errorf("invalid class %q (use owner, group or other)", s)
	}
}

// bit演算はせずにboolでもつ(今回はACLがメインだからそちらに重きをおく)
type BasePerms struct {
	Read    bool
	Write   bool
	Execute bool
}

// 要求された操作の許可の有無
func (p BasePerms) Allows(op Operation) (bool, error) {
	switch op {
	case OpRead:
		return p.Read, nil
	case OpWrite:
		return p.Write, nil
	case OpExecute:
		return p.Execute, nil
	default:
		return false, fmt.Errorf("unkown operation: %d", int(op))
	}
}

// 位置ごとに許可する文字を決め並び間違えを防ぐ
func ParseRWX(s string) (BasePerms, error) {
	if len(s) != 3 {
		return BasePerms{}, fmt.Errorf("invalid rwx string %q (expected 3 chars like rw- or r--)", s)
	}
	read, okR := parseFlag(s[0], 'r')
	write, okW := parseFlag(s[1], 'w')
	execute, okX := parseFlag(s[2], 'x')
	if !okR || !okW || !okX {
		return BasePerms{}, fmt.Errorf("invalid rwx string %q (expected 3 chars like rw- or r--)", s)
	}
	return BasePerms{Read: read, Write: write, Execute: execute}, nil
}

// 有効を表す文字か、-を判定する、okがfalseなら不正入力
func parseFlag(c byte, on byte) (value bool, ok bool) {
	switch c {
	case on:
		return true, true
	case '-':
		return false, true
	default:
		return false, false
	}
}

// 今回の本題
// ACLの1行を表す
// フィールドを小文字にし公開しないようにしているが、より強固なものにするならパッケージを分ける
type ACLEntry struct {
	kind    SubjectKind
	subject string // ユーザ名かグループ名
	effect  Effect
	ops     []Operation
}

// NewACLEntryを通った場合だけ、ACLEntryを返す
// コマンド実行時もjson読み込み時もこの関数を通す
func NewACLEntry(kind SubjectKind, subject string, effect Effect, ops []Operation) (ACLEntry, error) {

	if _, err := kind.Name(); err != nil {
		return ACLEntry{}, err
	}
	if _, err := effect.Name(); err != nil {
		return ACLEntry{}, nil
	}
	if isBlank(subject) {
		return ACLEntry{}, errors.New("ACL subject name must not be empty")
	}
	if len(ops) == 0 {
		return ACLEntry{}, errors.New("ACL operations must not be empty")
	}
	for i, op := range ops {
		name, err := op.Name() // 定義済みの操作か
		if err != nil {
			return ACLEntry{}, err
		}
		// 自分より前に同じ操作があれば重複エラー
		if slices.Contains(ops[:i], op) {
			return ACLEntry{}, fmt.Errorf("duplicate operation: %s", name)
		}
	}

	// 呼び出し側のスライスと中身が共有しないようにコピー(共有していると呼び出し側で操作した場合に壊れてしまう)
	copied := make([]Operation, len(ops))
	copy(copied, ops)

	return ACLEntry{kind: kind, subject: subject, effect: effect, ops: copied}, nil
}

// 指定された操作を含むかどうか(slicesによって簡略化)
func (e ACLEntry) Has(op Operation) bool {
	return slices.Contains(e.ops, op)
}

// 対象種別、対象名、が同じかどうかを返す
func (e ACLEntry) sameKey(kind SubjectKind, subject string, effect Effect) bool {
	return e.kind == kind && e.subject == subject && e.effect == effect
}

// 対象種別と対象名を文字列で(入力時と同じ)
func (e ACLEntry) SubjectLabel() (string, error) {
	kindName, err := e.kind.Name()
	if err != nil {
		return "", err
	}
	return kindName + " " + e.subject, nil
}

func (e ACLEntry) Format() (string, error) {
	key, err := describeKey(e.kind, e.subject, e.effect)
	if err != nil {
		return "", err
	}
	var ops strings.Builder
	for _, op := range e.ops {
		name, err := op.Name()
		if err != nil {
			return "", err
		}
		ops.WriteString(name)
	}
	return key + ": " + ops.String(), nil
}

// エラーメッセージ用にどのエントリかを返す
func describeKey(kind SubjectKind, subject string, effect Effect) (string, error) {
	kindName, err := kind.Name()
	if err != nil {
		return "", err
	}
	effectName, err := effect.Name()
	if err != nil {
		return "", err
	}
	return fmt.Sprintf("%s %s %s", effectName, kindName, subject), nil
}

type User struct {
	Name  string
	Group string // 所属グループは一つだけ
}

func NewUser(name, group string) (User, error) {
	if isBlank(name) {
		return User{}, errors.New("user name must not be empty")
	}
	if isBlank(group) {
		return User{}, errors.New("group name must not be empty")
	}
	return User{Name: name, Group: group}, nil
}

type File struct {
	Name       string
	Owner      string
	Group      string
	OwnerPerms BasePerms
	GroupPerms BasePerms
	OtherPerms BasePerms
	ACL        []ACLEntry
}

// ベース権限が全てfalseの状態で作る
func NewFile(name, owner, group string) (File, error) {
	if isBlank(name) {
		return File{}, errors.New("file name must not be empty")
	}
	if isBlank(owner) || isBlank(group) {
		return File{}, errors.New("file owner and group must not be empty")
	}
	return File{Name: name, Owner: owner, Group: group}, nil
}

func (f *File) SetBase(class BaseClass, perms BasePerms) error {
	switch class {
	case ClassOwner:
		f.OwnerPerms = perms
	case ClassGroup:
		f.GroupPerms = perms
	case ClassOther:
		f.OtherPerms = perms
	default:
		return fmt.Errorf("unknown base class: %d", int(class))
	}
	return nil
}

func (f File) BaseFor(class BaseClass) (BasePerms, error) {
	switch class {
	case ClassOwner:
		return f.OwnerPerms, nil
	case ClassGroup:
		return f.GroupPerms, nil
	case ClassOther:
		return f.OtherPerms, nil
	default:
		return BasePerms{}, fmt.Errorf("unknown base class: %d", int(class))
	}
}

// 重複がなければ末尾に追加
// コマンド実行時と読み込みの両方から呼ばれる
func (f *File) AddACL(entry ACLEntry) error {
	for _, existing := range f.ACL {
		if existing.sameKey(entry.kind, entry.subject, entry.effect) {
			key, err := describeKey(entry.kind, entry.subject, entry.effect)
			if err != nil {
				return err
			}
			return fmt.Errorf("ACL entry already exists: %s", key)
		}
	}
	f.ACL = append(f.ACL, entry)
	return nil
}

func (f *File) RemoveACL(kind SubjectKind, subject string, effect Effect) error {
	for i, existing := range f.ACL {
		if existing.sameKey(kind, subject, effect) {
			f.ACL = append(f.ACL[:i], f.ACL[i+1:]...)
			return nil
		}
	}
	key, err := describeKey(kind, subject, effect)
	if err != nil {
		return err
	}
	return fmt.Errorf("no such ACL entry: %s", key)
}

// 今回は一覧の順序を安定させるためにスライスで保持
type State struct {
	Users []User
	Files []File
}

func (s *State) FindUser(name string) *User {
	for i := range s.Users {
		if s.Users[i].Name == name {
			return &s.Users[i]
		}
	}
	return nil
}

func (s *State) FindFile(name string) *File {
	for i := range s.Files {
		if s.Files[i].Name == name {
			return &s.Files[i]
		}
	}
	return nil
}

func (s *State) groupExists(name string) bool {
	for _, u := range s.Users {
		if u.Group == name {
			return true
		}
	}
	return false
}

func (s *State) AddUser(u User) error {
	if s.FindUser(u.Name) != nil {
		return fmt.Errorf("user %q already exists", u.Name)
	}
	s.Users = append(s.Users, u)
	return nil
}

// 重複と参照整合性を検証して追加
func (s *State) AddFile(f File) error {
	if s.FindFile(f.Name) != nil {
		return fmt.Errorf("file %q already exists", f.Name)
	}
	if s.FindUser(f.Owner) == nil {
		return fmt.Errorf("owner %q not a registered user", f.Owner)
	}
	if !s.groupExists(f.Group) {
		return fmt.Errorf("group %q of file %q does not exist", f.Group, f.Name)
	}
	s.Files = append(s.Files, f)
	return nil
}

// ACLの対象が存在するかの検証
func (s *State) VaidateTarget(kind SubjectKind, subject string) error {
	// まず対象種別が正しいか、そのあとユーザーかグループかで存在チェック
	switch kind {
	case SubjectUser:
		if s.FindUser(subject) == nil {
			return fmt.Errorf("user %q is not registered", subject)
		}
		return nil
	case SubjectGroup:
		if !s.groupExists(subject) {
			return fmt.Errorf("group %q does not exist (nobody belongs to it)", subject)
		}
		return nil
	default:
		return fmt.Errorf("unknown subject kind: %d", int(kind))
	}
}

func isBlank(s string) bool {
	return strings.TrimSpace(s) == ""
}
