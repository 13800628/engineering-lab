import java.util.Scanner;

public class Cased {
  InputMenu inputMenu = new InputMenu();
  Decide decide = new Decide();

  void main() {
    System.out.println(inputMenu.addInput());
  }
}

class Decide {
  AllowRequest allowRequest = new AllowRequest();

  boolean changeAnyCase(String permission) {
    if (permission == null) {
      throw new IllegalArgumentException("役割を入力してください");
    }
    return switch (permission) {
      case "allow" -> true;
      case "deny" -> false;
      default -> throw new IllegalArgumentException("");
    };
  }

  String totalMessage(boolean decideKey) {
    if (decideKey) {
      return "OK, username: " + allowRequest.responseAllowName();
    } else {
      return "NO";
    }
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
      boolean result;

      if (input.equals("1")) {
        result = decide.changeAnyCase(option1);
      } else if (input.equals("2")) {
        result = decide.changeAnyCase(option2);
      } else {
        throw new IllegalArgumentException("番号を入力してください");
      }
      return decide.totalMessage(result);
    }
  }
}
// allowの場合にその後の処理を可能にするように

class AllowRequest {

  String responseAllowName() {
    return "Bob";
  }
}
