import java.util.Scanner;

public class Cased {
  InputMenu inputMenu = new InputMenu();

  void main() {
    System.out.println(inputMenu.addInput());
  }
}

enum Decision {
  ALLOW,
  DENY,
}

class Decide {
  AllowRequest allowRequest = new AllowRequest();

  Decision changeAnyCase(String permission) {
    if (permission == null) {
      throw new IllegalArgumentException("役割を入力してください");
    }
    return switch (permission) {
      case "allow" -> Decision.ALLOW;
      case "deny" -> Decision.DENY;
      default -> throw new IllegalArgumentException("");
    };
  }

  String totalMessage(Decision decision) {
    return switch (decision) {
      case ALLOW -> "OK, username: " + allowRequest.responseAllowName();
      case DENY -> "NO";
    };
  }
}

class InputMenu {
  Decide decide = new Decide();
  String option1 = "allow";
  String option2 = "deny";

  String addInput() {
    try (Scanner scanner = new Scanner(System.in)) {
      System.out.println("役職の番号を選んでください");
      System.out.println("1: " + option1);
      System.out.println("2: " + option2);

      String input = scanner.next();

      Decision result = switch (input) {
        case "1" -> decide.changeAnyCase(option1);
        case "2" -> decide.changeAnyCase(option2);
        default -> throw new IllegalArgumentException("番号を入力してください");
      };
      return decide.totalMessage(result);
    }
  }
}
// ここからまた対話型での処理可能か
class AllowRequest {

  String responseAllowName() {
    return "Bob";
  }
}
