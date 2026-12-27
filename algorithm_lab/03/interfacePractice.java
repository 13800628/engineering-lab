/**
 * interfacePractice
 */
public class interfacePractice implements Caluculator {

  @Override
  public int calc(int a, int b) {
    return a + b;
  }

  void main() {
    System.err.println(calc(3, 5));
  }
}

public interface Caluculator {

  int calc(int a, int b);
}