package main

import "fmt"

type Decision struct {
	Allowed bool
	Reason  string
}

func appliesTo(e ACLEntry, user User) (bool, error) {
	switch e.kind {
	case SubjectUser:
		return e.subject == user.Name, nil
	case SubjectGroup:
		return e.subject == user.Group, nil
	default:
		return false, fmt.Errorf("unknown subject kind: %d", int(e.kind))
	}
}

func Decide(user User, file File, op Operation) (Decision, error) {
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
		return Decision{Allowed: true, Reason: "ACL allow: " + label}, nil
	}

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
