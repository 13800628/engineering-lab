import java.util.List;

public class Main {

  void main() {
    List<Item> items = List.of(
        new Item("pen", 100),
        new Item("note", 400),
        new Item("PC", 40000));

    items.stream()
        .filter(item -> item.price() >= 400)
        .map(Item::price)
        .forEach(System.out::println);
  }
}

public record Item(String name, int price) {
}
