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

  boolean handler(int value) {
    return value > 0;
  }
}

class Mock {
  private final GlobalHandler globalHandler = new GlobalHandler();
  private int checkNum = -2;

  private boolean mockHandler() {
    return this.globalHandler.handler(this.checkNum);
  }

  int add() {
    this.checkNum += 9;
    return this.checkNum;
  }

  boolean search() {
    add();
    return mockHandler();
  }
}
