import java.util.List;

public class Main {
  ItemOperation itemOperation = new ItemOperation();
  ItemCreate itemCreate = new ItemCreate();

  void main() {
    List<Integer> prices = itemCreate.createItems();
    itemOperation.printSummary(prices);
  }
}

record Item(String name, int price) {
}

class ItemCreate {

  public List<Integer> createItems() {
    List<Item> shoppingItems = List.of(
        new Item("pen", 100),
        new Item("note", 400),
        new Item("PC", 40000));

    return shoppingItems.stream()
        .filter(item -> item.price() >= 400)
        .map(Item::price)
        .toList();
  }
}

class ItemOperation {
  void printSummary(List<Integer> prices) {
    prices.forEach(System.out::println);
  }
}