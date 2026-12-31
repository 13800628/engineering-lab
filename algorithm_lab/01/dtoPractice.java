public class dtoPractice {
  void main() {
    Conversion conversion = new Conversion();
    ProfileResponse profile = conversion.convert();
    System.out.println("取得プロフィールは: " + profile.summary());
  }
}

class Conversion {
  Name name = new Name();
  Age age = new Age();
  From from = new From();

  ProfileResponse convert() {
    return new ProfileResponse(
        name.Myname(),
        age.Myage(),
        from.Myfrom());
  }
}

record ProfileResponse(String name, int age, String from) {
  String summary() {
    return "%s, %d, %s".formatted(name, age, from);
  }
}

class Name {
  String Myname() {
    return "Ken";
  }
}

class Age {
  int Myage() {
    return 40;
  }
}

class From {
  String Myfrom() {
    return "UK";
  }
}
