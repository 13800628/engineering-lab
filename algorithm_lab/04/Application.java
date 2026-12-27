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

  boolean handler(int checkNum) {
    if (checkNum <= 0) {
      return false;
    }
    return true;
  }
}

class Mock {
  GlobalHandler globalHandler = new GlobalHandler();

  int checkNum = -2;

  int add() {
    checkNum += 9;
    return checkNum;
  }

  boolean search() {
    int addedValue = add();
    boolean result = globalHandler.handler(addedValue);
    return result;
  }
}
