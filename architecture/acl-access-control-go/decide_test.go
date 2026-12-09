package main

import "testing"

// テスト用のユーザー
var (
	userAlice = User{Name: "alice", Group: "dev"}
	userBob   = User{Name: "bob", Group: "dev"}
	userCarol = User{Name: "carol", Group: "ops"}
	userDave  = User{Name: "dave", Group: "ops"}
)

// NewACLEntryを呼び失敗したらテストを失敗させる
func mustEntry(t *testing.T, kind SubjectKind, subject string, effect Effect, ops ...Operation) ACLEntry {
	t.Helper()
	entry, err := NewACLEntry(kind, subject, effect, ops)
	if err != nil {
		t.Fatalf("NewACLEntry(%v, %q, %v, %v) falied: %v", kind, subject, effect, ops, err)
	}
	return entry
}

func newReportFile(t *testing.T, acl ...ACLEntry) File {
	t.Helper()
	file, err := NewFile("report.txt", "alice", "dev")
	if err != nil {
		t.Fatalf("NewFile failed: %v", err)
	}
	file.OwnerPerms = BasePerms{Read: true, Write: true}
	file.GroupPerms = BasePerms{Read: true}
	file.OtherPerms = BasePerms{Execute: true}
	for _, entry := range acl {
		if err := file.AddACL(entry); err != nil {
			t.Fatalf("AddACL failed: %v", err)
		}
	}
	return file
}

// 判定ロジック
func TestDecide(t *testing.T) {
	cases := []struct {
		name        string
		acl         []ACLEntry
		user        User
		op          Operation
		wantAllowed bool
		wantReason  string
	}{
		{name: "ベースのみ owner r は許可", user: userAlice, op: OpRead, wantAllowed: true, wantReason: "base: owner"},
		{name: "ベースのみ owner w は許可", user: userAlice, op: OpWrite, wantAllowed: true, wantReason: "base: owner"},
		{name: "ベースのみ owner x は拒否", user: userAlice, op: OpExecute, wantAllowed: false, wantReason: "base: owner"},
		{name: "ベースのみ group r は許可", user: userBob, op: OpRead, wantAllowed: true, wantReason: "base: group"},
		{name: "ベースのみ group w は拒否", user: userBob, op: OpWrite, wantAllowed: false, wantReason: "base: group"},
		{name: "ベースのみ group x は拒否", user: userBob, op: OpExecute, wantAllowed: false, wantReason: "base: group"},
		{name: "ベースのみ other r は拒否", user: userCarol, op: OpRead, wantAllowed: false, wantReason: "base: other"},
		{name: "ベースのみ other w は拒否", user: userCarol, op: OpWrite, wantAllowed: false, wantReason: "base: other"},
		{name: "ベースのみ other x は許可", user: userCarol, op: OpExecute, wantAllowed: true, wantReason: "base: other"},

		{
			name:        "user deny がベース許可を覆す",
			acl:         []ACLEntry{mustEntry(t, SubjectUser, "bob", EffectDeny, OpRead)},
			user:        userBob,
			op:          OpRead,
			wantAllowed: false,
			wantReason:  "ACL deny: user bob",
		},
		{
			name:        "user allow がベース拒否を覆す",
			acl:         []ACLEntry{mustEntry(t, SubjectUser, "carol", EffectAllow, OpRead)},
			user:        userCarol,
			op:          OpRead,
			wantAllowed: true,
			wantReason:  "ACL allow: user carol",
		},
		{
			name: "allow が先, group deny が後でもdenyが優先に",
			acl: []ACLEntry{
				mustEntry(t, SubjectUser, "carol", EffectAllow, OpRead),
				mustEntry(t, SubjectGroup, "ops", EffectDeny, OpRead),
			},
			user:        userCarol,
			op:          OpRead,
			wantAllowed: false,
			wantReason:  "ACL deny: group ops",
		},
		{
			name: "denyが先、group deny が後でもdenyが優先",
			acl: []ACLEntry{
				mustEntry(t, SubjectGroup, "ops", EffectDeny, OpRead),
				mustEntry(t, SubjectUser, "carol", EffectAllow, OpRead),
			},
			user:        userCarol,
			op:          OpRead,
			wantAllowed: false,
			wantReason:  "ACL deny: group ops",
		},
		{
			name:        "ownerにもACL deny を有効に",
			acl:         []ACLEntry{mustEntry(t, SubjectUser, "alice", EffectDeny, OpWrite)},
			user:        userAlice,
			op:          OpWrite,
			wantAllowed: false,
			wantReason:  "ACL deny: user alice",
		},
		{
			name:        "deny w は r の判定に影響しない",
			acl:         []ACLEntry{mustEntry(t, SubjectUser, "bob", EffectDeny, OpWrite)},
			user:        userBob,
			op:          OpRead,
			wantAllowed: true,
			wantReason:  "base: group",
		},
		{
			name:        "該当エントリなしならベースで判定",
			acl:         []ACLEntry{mustEntry(t, SubjectGroup, "ops", EffectAllow, OpExecute)},
			user:        userAlice,
			op:          OpExecute,
			wantAllowed: false,
			wantReason:  "base: owner",
		},
		{
			name: "他ユーザー宛のdenyは無関係なユーザーに効かない",
			acl: []ACLEntry{
				mustEntry(t, SubjectUser, "carol", EffectDeny, OpRead),
				mustEntry(t, SubjectUser, "dave", EffectAllow, OpWrite),
			},
			user:        userBob,
			op:          OpRead,
			wantAllowed: true,
			wantReason:  "base: group",
		},
		{
			name: "他ユーザー宛のallowは同じグループの別ユーザーに効かない",
			acl: []ACLEntry{
				mustEntry(t, SubjectUser, "carol", EffectDeny, OpRead),
				mustEntry(t, SubjectUser, "dave", EffectAllow, OpWrite),
			},
			user:        userCarol,
			op:          OpWrite,
			wantAllowed: false,
			wantReason:  "base: other",
		},
		{
			name:        "group allowがベース拒否を覆す",
			acl:         []ACLEntry{mustEntry(t, SubjectGroup, "ops", EffectAllow, OpRead)},
			user:        userDave,
			op:          OpRead,
			wantAllowed: true,
			wantReason:  "ACL allow: group ops",
		},
		{
			name:        "複数操作を含むエントリは、含まれる操作全てに効く",
			acl:         []ACLEntry{mustEntry(t, SubjectUser, "bob", EffectDeny, OpRead, OpWrite)},
			user:        userBob,
			op:          OpRead,
			wantAllowed: false,
			wantReason:  "ACL deny: user bob",
		},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			file := newReportFile(t, tc.acl...)

			got, err := Decide(tc.user, file, tc.op)
			if err != nil {
				t.Fatalf("Decide returned an error: %v", err)
			}
			if got.Allowed != tc.wantAllowed {
				t.Errorf("Allow = %v, want %v", got.Allowed, tc.wantAllowed)
			}
			if got.Reason != tc.wantReason {
				t.Errorf("Reason = %q, want %q", got.Reason, tc.wantReason)
			}
		})
	}
}

func TestDecideUnknownOperation(t *testing.T) {
	file := newReportFile(t)
	for _, op := range []Operation{Operation(0), Operation(99)} {
		if _, err := Decide(userAlice, file, op); err == nil {
			t.Errorf("Decide with operation %d should return an error", int(op))
		}
	}
}

func TestDecideCorruptEntry(t *testing.T) {
	cases := []struct {
		name  string
		entry ACLEntry
	}{
		{
			name:  "未定義の Kind を持つエントリ",
			entry: ACLEntry{kind: SubjectKind(99), subject: "bob", effect: EffectDeny, ops: []Operation{OpRead}},
		},
		{
			name:  "未定義の Effect を持つエントリ",
			entry: ACLEntry{kind: SubjectUser, subject: "bob", effect: Effect(99), ops: []Operation{OpRead}},
		},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			file := newReportFile(t)
			file.ACL = []ACLEntry{tc.entry}

			if _, err := Decide(userBob, file, OpRead); err == nil {
				t.Error("Decide should return an error for a corrupt entry")
			}
		})
	}
}
