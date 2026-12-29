public class cased {
  Decide decide = new Decide();

  void main() {
    System.out.println(decide.totalMessage());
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

  String totalMessage() {
    boolean key = changeAnyCase("allow");
    if (key) {
      return "OK";
    } else {
      return "NO";
    }
  }
}
