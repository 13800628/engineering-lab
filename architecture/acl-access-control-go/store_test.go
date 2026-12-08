// store_test.go
// 保存→読み込みのラウンドトリップと、不正な state.json の拒否のテスト。
package main

import (
	"os"
	"reflect"
	"strings"
	"testing"
)

// useTempDir はテスト中のカレントディレクトリを、空の一時ディレクトリに切り替える。
//
// 【なぜこうするのか】
// store.go の保存先は定数("state.json" = カレントディレクトリからの相対パス)で、
// テストから差し替えられない。既存コードを変えない方針なので、
// カレントディレクトリのほうを一時ディレクトリに移して、
// 実験フォルダの本物の state.json に触れないようにする。
// t.Chdir(Go 1.24 以降)はテスト終了時に元のディレクトリへ自動で戻してくれる。
// ただしプロセス全体の状態を変えるので、t.Parallel() とは併用できない。
func useTempDir(t *testing.T) {
	t.Helper()
	t.Chdir(t.TempDir())
}

func writeStateFile(t *testing.T, content string) {
	t.Helper()
	if err := os.WriteFile(stateFilePath, []byte(content), 0o644); err != nil {
		t.Fatalf("cannot write state file: %v", err)
	}
}

func readStateFile(t *testing.T) string {
	t.Helper()
	data, err := os.ReadFile(stateFilePath)
	if err != nil {
		t.Fatalf("cannot read state file: %v", err)
	}
	return string(data)
}

// addACL は File に ACL エントリを追加するヘルパー(失敗したらテストを止める)。
func addACL(t *testing.T, file *File, entries ...ACLEntry) {
	t.Helper()
	for _, entry := range entries {
		if err := file.AddACL(entry); err != nil {
			t.Fatalf("AddACL failed: %v", err)
		}
	}
}

// buildRoundTripState は、ラウンドトリップ用の状態を組み立てる。
// 複数のユーザー・ファイル、allow / deny、user / group、複数操作を含める。
// ベース権限は各ファイルとも owner / group / other で違う値にして、
// 保存・読み込みでの取り違えを検出できるようにする。
func buildRoundTripState(t *testing.T) State {
	t.Helper()

	var state State
	for _, u := range []User{userAlice, userBob, userCarol} {
		if err := state.AddUser(u); err != nil {
			t.Fatalf("AddUser failed: %v", err)
		}
	}

	report, err := NewFile("report.txt", "alice", "dev")
	if err != nil {
		t.Fatalf("NewFile failed: %v", err)
	}
	report.OwnerPerms = BasePerms{Read: true, Write: true} // rw-
	report.GroupPerms = BasePerms{Read: true}              // r--
	report.OtherPerms = BasePerms{Execute: true}           // --x
	addACL(t, &report,
		mustEntry(t, SubjectUser, "bob", EffectDeny, OpRead),
		mustEntry(t, SubjectUser, "carol", EffectAllow, OpRead, OpWrite), // 複数操作
		mustEntry(t, SubjectGroup, "ops", EffectDeny, OpWrite),
	)
	if err := state.AddFile(report); err != nil {
		t.Fatalf("AddFile failed: %v", err)
	}

	notes, err := NewFile("notes.txt", "carol", "ops")
	if err != nil {
		t.Fatalf("NewFile failed: %v", err)
	}
	notes.OwnerPerms = BasePerms{Read: true, Write: true, Execute: true} // rwx
	notes.GroupPerms = BasePerms{}                                       // ---
	notes.OtherPerms = BasePerms{Read: true}                             // r--
	addACL(t, &notes,
		mustEntry(t, SubjectGroup, "dev", EffectAllow, OpRead),
	)
	if err := state.AddFile(notes); err != nil {
		t.Fatalf("AddFile failed: %v", err)
	}

	return state
}

// TestSaveLoadRoundTrip は、保存して読み込み直した結果が元の状態と一致することを確かめる。
//
// reflect.DeepEqual は、小文字(非公開)のフィールドも含めて中身を再帰的に比較する。
// ACLEntry は非公開フィールドだけなので、比較にはこれが使える。
func TestSaveLoadRoundTrip(t *testing.T) {
	useTempDir(t)
	want := buildRoundTripState(t)

	if err := SaveState(want); err != nil {
		t.Fatalf("SaveState failed: %v", err)
	}
	got, err := LoadState()
	if err != nil {
		t.Fatalf("LoadState failed: %v", err)
	}

	if !reflect.DeepEqual(got, want) {
		t.Errorf("loaded state differs from saved state\n got: %+v\nwant: %+v", got, want)
	}
}

// TestLoadStateNoFile は、state.json が無いとき空の状態として扱われることを確かめる。
func TestLoadStateNoFile(t *testing.T) {
	useTempDir(t)

	got, err := LoadState()
	if err != nil {
		t.Fatalf("LoadState failed: %v", err)
	}
	if len(got.Users) != 0 || len(got.Files) != 0 {
		t.Errorf("expected an empty state, got %+v", got)
	}
}

// ============================================================
// 不正な state.json のテスト
// ============================================================
//
// 【ここでの工夫: 「正常な JSON」を土台に、1か所だけ壊す】
// 不正なデータを毎回ゼロから書くと、「意図した理由とは別の理由で」
// エラーになっていても気づけない(例: カンマ1つの書き間違い)。
// そこで、まず正常な JSON が確実に読めること(TestLoadStateValid)を確かめ、
// 各ケースはそこから1か所だけ変える。すると、エラーの原因は
// その1か所だと言い切れる。
// 既存コードのエラーは文字列なので、理由の種類までは比較できない。
// その代わりにこの方法で、理由を絞り込んでいる。

const bobDenyEntryJSON = `{"kind": "user", "subject": "bob", "effect": "deny", "operations": ["r"]}`

const usersJSON = `[
    {"name": "alice", "group": "dev"},
    {"name": "bob", "group": "dev"}
  ]`

const reportFileJSON = `{
      "name": "report.txt",
      "owner": "alice",
      "group": "dev",
      "owner_perms": {"read": true, "write": true, "execute": false},
      "group_perms": {"read": true, "write": false, "execute": false},
      "other_perms": {"read": false, "write": false, "execute": false},
      "acl": [` + bobDenyEntryJSON + `]
    }`

const validStateJSON = `{"users": ` + usersJSON + `, "files": [` + reportFileJSON + `]}`

// files を users より前に書いた、正常な JSON(並び順に依存しないことの確認用)
const filesFirstStateJSON = `{"files": [` + reportFileJSON + `], "users": ` + usersJSON + `}`

// mutate は base の中の old を replacement に1回だけ置き換える。
// old が見つからなければテストを失敗させる。
// (置き換えが空振りして「壊したつもりが正常なまま」になるのを防ぐ)
func mutate(t *testing.T, base, old, replacement string) string {
	t.Helper()
	if !strings.Contains(base, old) {
		t.Fatalf("mutate: %q not found in base JSON", old)
	}
	return strings.Replace(base, old, replacement, 1)
}

// TestLoadStateValid は、土台の JSON が正常に読めることを確かめる(コントロール)。
func TestLoadStateValid(t *testing.T) {
	useTempDir(t)
	writeStateFile(t, validStateJSON)

	got, err := LoadState()
	if err != nil {
		t.Fatalf("LoadState failed: %v", err)
	}
	if len(got.Users) != 2 || len(got.Files) != 1 || len(got.Files[0].ACL) != 1 {
		t.Errorf("unexpected state: %+v", got)
	}
}

// TestLoadStateOrderIndependent は、JSON 内で files が users より前にあっても
// 読めることを確かめる。users を全部読んでから files を調べる2段階の走査にした目的。
func TestLoadStateOrderIndependent(t *testing.T) {
	useTempDir(t)
	writeStateFile(t, filesFirstStateJSON)

	if _, err := LoadState(); err != nil {
		t.Fatalf("LoadState failed for files-first JSON: %v", err)
	}
}

func TestLoadStateRejectsInvalid(t *testing.T) {
	cases := []struct {
		name    string
		content string
	}{
		{"JSON破損", `{broken`},
		{"必須フィールド欠落: file の owner", mutate(t, validStateJSON, `"owner": "alice",`, ``)},
		{"必須フィールド欠落: ACL の operations", mutate(t, validStateJSON, `, "operations": ["r"]`, ``)},
		{"型が不正: read が文字列", mutate(t, validStateJSON, `"read": true`, `"read": "yes"`)},
		{"存在しない owner", mutate(t, validStateJSON, `"owner": "alice"`, `"owner": "zed"`)},
		{"存在しない ACL 対象", mutate(t, validStateJSON, `"subject": "bob"`, `"subject": "zed"`)},
		{"重複エントリ", mutate(t, validStateJSON, bobDenyEntryJSON, bobDenyEntryJSON+", "+bobDenyEntryJSON)},
		{"定義外の effect 値", mutate(t, validStateJSON, `"effect": "deny"`, `"effect": "maybe"`)},
		{"operations が空", mutate(t, validStateJSON, `["r"]`, `[]`)},
		{"定義外の operation", mutate(t, validStateJSON, `["r"]`, `["z"]`)},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			useTempDir(t)
			writeStateFile(t, tc.content)

			if _, err := LoadState(); err == nil {
				t.Fatal("expected an error, got nil")
			}

			// LoadState 自体がファイルを書き換えていないこと。
			// (検証に失敗したら保存まで進ませない、という全体の保証は main.go の run が担う。
			//  main.go はこのテストの範囲外なので、ここで確認するのは読み込み側だけ。)
			if after := readStateFile(t); after != tc.content {
				t.Error("state.json was modified by LoadState")
			}
		})
	}
}
