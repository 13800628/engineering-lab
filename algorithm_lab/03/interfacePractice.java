/**
 * interfacePractice
 */
public class interfacePractice {
  Add add = new Add();
  Sub sub = new Sub();

  void main() {
    System.err.println(add.result());
    System.err.println(sub.calc(3, 1));
  }
}

public interface Caluculator {

  int calc(int a, int b);
}

public class Add extends Mid {
  public int result() {
    return calc(a, b);
  }
}

public class Sub implements Caluculator {

  @Override
  public int calc(int a, int b) {
    return a - b;
  }
}

public class Mid implements Caluculator {

  int a = 50;
  int b = 30;

  @Override
  public int calc(int a, int b) {
    return a + b;
  }
}