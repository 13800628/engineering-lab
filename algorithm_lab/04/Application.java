public class Application {
  Mock mock = new Mock();

  void main() {
    if (!mock.search()) {
      System.out.println("負の数");
    } else {
      System.err.println("正の数");
    }
  }
}

public class GlobalHandler {

  boolean handler() {
    return false;
  }
}

class Mock {
  GlobalHandler globalHandler = new GlobalHandler();

  int checkNum = -2;

  boolean handler() {
    return checkNum > 0;
  }

  int add() {
    checkNum += 9;
    return checkNum;
  }

  boolean search() {
    add();
    return handler();
  }
}
