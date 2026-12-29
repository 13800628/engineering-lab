import java.util.Scanner;

public class Cased {
  InputMenu inputMenu = new InputMenu();
  Decide decide = new Decide();

  void main() {
    System.out.println(inputMenu.addInput());
  }
}

class Decide {
  // defaultでは例外を投げるような形にしたかったがboolなのでできないので型変更か
  boolean changeAnyCase(String permission) {
    switch (permission) {
      case "allow":
        return true;
      case "deny":
        return false;
      default:
        return false;
    }
  }

  String totalMessage(boolean decideKey) {
    if (decideKey) {
      return "OK";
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
      boolean result = false;

      if (input.equals("1")) {
        result = decide.changeAnyCase(option1);
      } else if (input.equals("2")) {
        result = decide.changeAnyCase(option2);
      }
      return decide.totalMessage(result);
    }
  }
}

// allowの場合にその後の処理を可能にするように

