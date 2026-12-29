import java.util.Scanner;

public class cased {
  InputMenu inputMenu = new InputMenu();
  Decide decide = new Decide();

  void main() {
    System.out.println(inputMenu.addInput());
  }
}

class Decide {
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

  String totalMessage(boolean key) {
    if (key) {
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
      System.out.println("役職選んでください");
      System.out.println("1: " + option1);
      System.out.println("2: " + option2);

      String input = scanner.nextLine();
      boolean result = false;

      if (input.equals("1")) {
        result = decide.changeAnyCase(input);
      } else if (input.equals("2")) {
        result = decide.changeAnyCase(input);
      }
      return decide.totalMessage(result);
    }
  }
}
