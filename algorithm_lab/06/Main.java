import java.util.List;

public class Main {
  ItemCreate itemCreate = new ItemCreate();

  void main() {
    itemCreate.create();
  }
}

record Item(String name, int price) {
}

class ItemCreate {

  public void create() {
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