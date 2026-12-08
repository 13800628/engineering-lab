package main

import (
	"testing"
)

func TestNewACLEntry(t *testing.T) {
	cases := []struct {
		name    string
		kind    SubjectKind
		subject string
		effect  Effect
		ops     []Operation
		wantErr bool
	}{
		{"正常: user deny r", SubjectUser, "bob", EffectDeny, []Operation{OpRead}, false},
		{"正常: user group allow rwx", SubjectGroup, "dev", EffectAllow, []Operation{OpRead, OpWrite, OpExecute}, false},

		{"対象名が空", SubjectUser, "", EffectDeny, []Operation{OpRead}, true},
		{"対象名が空白のみ", SubjectUser, "   ", EffectDeny, []Operation{OpRead}, true},

		{"操作が空(nil)", SubjectUser, "bob", EffectDeny, nil, true},
		{"操作が空(長さ0)", SubjectUser, "bob", EffectDeny, []Operation{}, true},

		{"操作の重複(隣り合う)", SubjectUser, "bob", EffectDeny, []Operation{OpRead, OpRead}, true},
		{"操作の重複(離れている)", SubjectUser, "bob", EffectDeny, []Operation{OpRead, OpWrite, OpRead}, true},

		{"未定義の Kind(ゼロ値)", SubjectKind(0), "bob", EffectDeny, []Operation{OpRead}, true},
		{"未定義の Kind(範囲外)", SubjectKind(99), "bob", EffectDeny, []Operation{OpRead}, true},

		{"未定義の Effect(ゼロ値)", SubjectUser, "bob", Effect(0), []Operation{OpRead}, true},
		{"未定義の Effect(範囲外)", SubjectUser, "bob", Effect(99), []Operation{OpRead}, true},

		{"未定義の Operation(ゼロ値)", SubjectUser, "bob", EffectDeny, []Operation{Operation(0)}, true},
		{"未定義の Operation(範囲外)", SubjectUser, "bob", EffectDeny, []Operation{OpRead, Operation(99)}, true},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			entry, err := NewACLEntry(tc.kind, tc.subject, tc.effect, tc.ops)

			if tc.wantErr {
				if err == nil {
					t.Fatalf("expected an error, got nil")
				}
				return
			}
			if err != nil {
				t.Fatalf("unexpected error: %v", err)
			}
			for _, op := range tc.ops {
				if !entry.Has(op) {
					t.Errorf("entry should contain operation %d", int(op))
				}
			}
		})
	}
}

func TestNewACLEntryCopiesOperations(t *testing.T) {
	ops := []Operation{OpRead, OpWrite}
	entry, err := NewACLEntry(SubjectUser, "bob", EffectDeny, ops)
	if err != nil {
		t.Fatalf("unexpected errror: %v", err)
	}

	ops[0] = OpExecute

	if !entry.Has(OpRead) || !entry.Has(OpWrite) {
		t.Errorf("entry should still have the original operations (r, w)")
	}
	if entry.Has(OpExecute) {
		t.Error("entry must not be affected by later changes to the caller's slices")
	}
}

func TestFileAddACLDuplicate(t *testing.T) {
	file, err := NewFile("repoty.txt", "alice", "dev")
	if err != nil {
		t.Fatalf("NewFile failed: %v", err)
	}

	steps := []struct {
		name    string
		entry   ACLEntry
		wantErr bool
	}{
		{"最初の user bob deny r は追加できる", mustEntry(t, SubjectUser, "bob", EffectDeny, OpRead), false},
		{"同じ (user, bob, deny) は操作が違っても重複", mustEntry(t, SubjectUser, "bob", EffectDeny, OpWrite), true},
		{"効果が違えば別エントリ", mustEntry(t, SubjectUser, "bob", EffectAllow, OpRead), false},
		{"対象種別が違えば別エントリ(同名のグループ)", mustEntry(t, SubjectGroup, "bob", EffectDeny, OpRead), false},
		{"対象名が違えば別エントリ", mustEntry(t, SubjectUser, "carol", EffectDeny, OpRead), false},
	}

	for _, step := range steps {
		t.Run(step.name, func(t *testing.T) {
			err := file.AddACL(step.entry)
			if step.wantErr && err == nil {
				t.Error("expected an error, got nil")
			}
			if !step.wantErr && err != nil {
				t.Errorf("unexpected error: %v", err)
			}
		})
	}

	if len(file.ACL) != 4 {
		t.Errorf("len(ACL) = %d, want 4", len(file.ACL))
	}
}

func TestValidateTarget(t *testing.T) {
	state := State{Users: []User{userAlice, userBob, userCarol}}

	cases := []struct {
		name    string
		kind    SubjectKind
		subject string
		wantErr bool
	}{
		{"登録済みユーザー", SubjectUser, "alice", false},
		{"未登録ユーザー", SubjectUser, "zed", true},
		{"所属者がいるグループ", SubjectGroup, "dev", false},
		{"誰も所属しないグループ", SubjectGroup, "nogroup", true},
		{"ユーザー名をグループとして指定", SubjectGroup, "alice", true},
		{"グループ名をユーザーとして指定", SubjectUser, "dev", true},
		{"未定義の Kind", SubjectKind(99), "alice", true},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			err := state.VaidateTarget(tc.kind, tc.subject)
			if tc.wantErr && err == nil {
				t.Error("expected an error, got nil")
			}
			if !tc.wantErr && err != nil {
				t.Errorf("unexpected error: %v", err)
			}
		})
	}
}

func TestParseRWX(t *testing.T) {
	cases := []struct {
		name    string
		input   string
		want    BasePerms
		wantErr bool
	}{
		{"rw-", "rw-", BasePerms{Read: true, Write: true}, false},
		{"r--", "r--", BasePerms{Read: true}, false},
		{"---", "---", BasePerms{}, false},
		{"rwx", "rwx", BasePerms{Read: true, Write: true, Execute: true}, false},

		{"空文字", "", BasePerms{}, true},
		{"2文字", "rw", BasePerms{}, true},
		{"4文字", "rw--", BasePerms{}, true},
		{"並びが不正 wr-", "wr-", BasePerms{}, true},
		{"位置が不正 -rw", "-rw", BasePerms{}, true},
		{"定義外の文字", "r-z", BasePerms{}, true},
		{"大文字", "RW-", BasePerms{}, true},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			got, err := ParseRWX(tc.input)
			if tc.wantErr {
				if err == nil {
					t.Fatal("expected an error, got nil")
				}
				return
			}
			if err != nil {
				t.Fatalf("unexpected error: %v", err)
			}
			if got != tc.want {
				t.Errorf("ParseRWX(%q) = %+v, want %+v", tc.input, got, tc.want)
			}
		})
	}
}
