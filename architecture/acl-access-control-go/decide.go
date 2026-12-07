package main

import "fmt"

// 権限判定のロジック

// Decisionは判定結果とその理由のセット
// 理由はなぜ拒否されたかなどがわからないとACLとベース権限のどちらが原因なのかわからないため
type Decision struct {
	Allowed bool
	Reason  string // "ACL deny: user bob" / "base: group"
}

// エントリがこのユーザーに該当するのかを判定する
func appliesTo(e ACLEntry, user User) (bool, error) {
	switch e.kind {
	// ユーザー本人か所属グループなら該当
	case SubjectUser:
		return e.subject == user.Name, nil
	case SubjectGroup:
		return e.subject == user.Group, nil
	default:
		return false, fmt.Errorf("unknown subject kind: %d", int(e.kind))
	}
}

// userがfileに対してopを行えるかを判定する
func Decide(user User, file File, op Operation) (Decision, error) {
	// 該当エントリのうち、opを含むかをみる
	// 一つでもDenyがあれば拒否、なければAllowのうち最初のものから採用
	if _, err := op.Name(); err != nil {
		return Decision{}, err
	}

	var firstDeny, firstAllow *ACLEntry
	for i := range file.ACL {
		e := &file.ACL[i]

		applies, err := appliesTo(*e, user)
		if err != nil {
			return Decision{}, err
		}
		if !applies || !e.Has(op) {
			continue
		}

		switch e.effect {
		case EffectDeny:
			if firstDeny == nil {
				firstDeny = e
			}
		case EffectAllow:
			if firstAllow == nil {
				firstAllow = e
			}
		default:
			return Decision{}, fmt.Errorf("unknown effect: %d", int(e.effect))
		}
	}

	if firstDeny != nil {
		label, err := firstDeny.SubjectLabel()
		if err != nil {
			return Decision{}, err
		}
		return Decision{Allowed: false, Reason: "ACL deny: " + label}, nil
	}
	if firstAllow != nil {
		label, err := firstAllow.SubjectLabel()
		if err != nil {
			return Decision{}, err
		}
		return Decision{Allowed: true, Reason: "ACL allow: " + label}, nil
	}

	// ACLで決まらなくて初めてベース権限で判定する
	// 今回は判定を簡易的にするためにownerでもgroupでもない場合はotherとして判定する
	class := ClassOther
	switch {
	case user.Name == file.Owner:
		class = ClassOwner
	case user.Group == file.Group:
		class = ClassGroup
	}

	perms, err := file.BaseFor(class)
	if err != nil {
		return Decision{}, err
	}
	allowed, err := perms.Allows(op)
	if err != nil {
		return Decision{}, err
	}
	clasName, err := class.Name()
	if err != nil {
		return Decision{}, err
	}
	return Decision{Allowed: allowed, Reason: "base: " + clasName}, nil
}
