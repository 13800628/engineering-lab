package main

import (
	"fmt"
	"os"
)

// コマンドの分岐と各コマンドの処理
const usage = `usage+
  acl user add <name> <group>
  acl file create <file> <owner>
  acl base set <file> owner|group|other <rwx>
  acl acl add <file> user|group <name> allow|deny <ops>
  acl acl remove <file> user|group <name> allow|deny
  acl acl list <file>
  acl check <user> <file> r|w|x`

func main() {
	if err := run(os.Args[1:]); err != nil {
		fmt.Fprintln(os.Stderr, "error:", err)
		os.Exit(1)
	}
}

func run(args []string) error {
	key, rest, err := splitCommand(args)
	if err != nil {
		return err
	}

	// 状態を読み込み検証
	state, err := LoadState()
	if err != nil {
		return err
	}

	// 状態変更をするコマンドだけを管理
	mutates := false
	switch key {
	case "user add":
		mutates = true
		err = cmdUserAdd(&state, rest)
	case "file create":
		mutates = true
		err = cmdFileCreate(&state, rest)
	case "base set":
		mutates = true
		err = cmdBaseSet(&state, rest)
	case "acl add":
		mutates = true
		err = cmdACLAdd(&state, rest)
	case "acl remove":
		mutates = true
		err = cmdACLRemove(&state, rest)
	case "acl list":
		err = cmdACLList(&state, rest)
	case "check":
		err = cmdCheck(&state, rest)
	default:
		err = fmt.Errorf("unknown command %q\n%s", key, usage)
	}
	// 失敗したコマンドは保存せず、失敗を弾いて保存する
	if err != nil {
		return err
	}
	if mutates {
		return SaveState(state)
	}
	return nil
}

// サブコマンドを決定する
func splitCommand(args []string) (key string, rest []string, err error) {
	if len(args) == 0 {
		return "", nil, fmt.Errorf("no command given\n%s", usage)
	}
	// checkだけ一語なので特別に処理
	if args[0] == "check" {
		return "check", args[1:], nil
	}
	if len(args) < 2 {
		return "", nil, fmt.Errorf("incomplete command %q\n%s", args[0], usage)
	}
	return args[0] + " " + args[1], args[2:], nil
}

// 引数の個数を検査する
func needArgs(args []string, n int, usageLine string) error {
	if len(args) != n {
		return fmt.Errorf("usage: %s", usageLine)
	}
	return nil
}

func cmdUserAdd(state *State, args []string) error {
	if err := needArgs(args, 2, "acl user add <name> <group>"); err != nil {
		return err
	}
	user, err := NewUser(args[0], args[1])
	if err != nil {
		return err
	}
	if err := state.AddUser(user); err != nil {
		return err
	}
	fmt.Printf("user added: %s (group: %s)\n", user.Name, user.Group)
	return nil
}

func cmdFileCreate(state *State, args []string) error {
	if err := needArgs(args, 2, "acl file create <file> <owner>"); err != nil {
		return err
	}
	owner := state.FindUser(args[1])
	if owner == nil {
		return fmt.Errorf("owner %q is not a registered user", args[1])
	}
	// ベース権限は全てfalseから
	file, err := NewFile(args[0], owner.Name, owner.Group)
	if err != nil {
		return err
	}
	if err := state.AddFile(file); err != nil {
		return err
	}
	fmt.Printf("file created: %s (owner: %s, group: %s)\n", file.Name, file.Owner, file.Group)
	return nil
}

func cmdBaseSet(state *State, args []string) error {
	if err := needArgs(args, 3, "acl base set <file> owner|group|other <rwx>"); err != nil {
		return err
	}
	file := state.FindFile(args[0])
	if file == nil {
		return fmt.Errorf("file %q not found", args[0])
	}
	class, err := ParseBaseClass(args[1])
	if err != nil {
		return err
	}
	perms, err := ParseRWX(args[2])
	if err != nil {
		return err
	}
	if err := file.SetBase(class, perms); err != nil {
		return err
	}
	fmt.Printf("base set: %s %s %s\n", file.Name, args[1], args[2])
	return nil
}

func cmdACLAdd(state *State, args []string) error {
	if err := needArgs(args, 5, "acl cla add <file> user|group <name> allow|deny <ops>"); err != nil {
		return err
	}
	file := state.FindFile(args[0])
	if file == nil {
		return fmt.Errorf("file %q not found", args[0])
	}

	// 文字列から独自型への変更(不正なものは弾く)
	kind, err := ParseSubjectKind(args[1])
	if err != nil {
		return err
	}
	effect, err := ParseEffect(args[3])
	if err != nil {
		return err
	}
	ops, err := ParseOperations(args[4])
	if err != nil {
		return err
	}

	// 検証後、エントリへ
	entry, err := NewACLEntry(kind, args[2], effect, ops)
	if err != nil {
		return err
	}
	if err := state.VaidateTarget(entry.kind, entry.subject); err != nil {
		return err
	}
	if err := file.AddACL(entry); err != nil {
		return err
	}

	text, err := entry.Format()
	if err != nil {
		return err
	}
	fmt.Printf("ACL entry added: %s\n", text)
	return nil
}

func cmdACLRemove(state *State, args []string) error {
	if err := needArgs(args, 4, "acl acl remove <file> user|group <name> allow|deny"); err != nil {
		return err
	}
	file := state.FindFile(args[0])
	if file == nil {
		return fmt.Errorf("file %q not found", args[0])
	}
	kind, err := ParseSubjectKind(args[1])
	if err != nil {
		return err
	}
	effect, err := ParseEffect(args[3])
	if err != nil {
		return err
	}
	if err := file.RemoveACL(kind, args[2], effect); err != nil {
		return err
	}
	fmt.Printf("ACL entry removed: %s %s %s\n", args[3], args[1], args[2])
	return nil
}

func cmdACLList(state *State, args []string) error {
	if err := needArgs(args, 1, "acl acl list <file>"); err != nil {
		return err
	}
	file := state.FindFile(args[0])
	if file == nil {
		return fmt.Errorf("file %q not found", args[0])
	}
	if len(file.ACL) == 0 {
		fmt.Println("no ACL entries")
		return nil
	}

	for i, entry := range file.ACL {
		text, err := entry.Format()
		if err != nil {
			return err
		}
		fmt.Printf("%d. %s\n", i+1, text)
	}
	return nil
}

func cmdCheck(state *State, args []string) error {
	if err := needArgs(args, 3, "acl check <user> <file> r|w|x"); err != nil {
		return err
	}
	user := state.FindUser(args[0])
	if user == nil {
		return fmt.Errorf("user %q not found", args[0])
	}
	file := state.FindFile(args[1])
	if file == nil {
		return fmt.Errorf("file %q not found", args[1])
	}
	op, err := ParseOperation(args[2])
	if err != nil {
		return err
	}

	decision, err := Decide(*user, *file, op)
	if err != nil {
		return err
	}
	fmt.Printf("%t (%s)\n", decision.Allowed, decision.Reason)
	return nil
}
