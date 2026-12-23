public class layeredPractice {
  AccountControl accountControl = new AccountControl();
  AccountService accountService = new AccountService();

  void main() {
    System.out.println(accountControl.getAccount());
    System.out.println(accountControl.putAccount());
  }
}

/**
 * 変容前
 * class AccountService {
 * AccountDomain accountDomain = new AccountDomain(
 * KenProfile.SAMPLE_USER.nameValue(),
 * KenProfile.SAMPLE_USER.ageValue());
 * 
 * AccountDomain getProfile() {
 * return accountDomain;
 * }
 * }
 * 
 */

class AccountService {
  toService toservice = new toService();

  AccountDomain getProfile() {
    return toservice.trance();
  }

  // 更新処理を行う処理を追記した
  // 引数を指定してそれを更新するように（一般的な更新処理にあり得るかと思われる形に）
  AccountDomain changeProfile(String name, int age) {
    AccountDomain changeAccount = new AccountDomain(name, age);
    return changeAccount;
  }
}

class toService {

  AccountDomain trance() {
    return KenProfile.SAMPLE_USER.toDomain();
  }
}

// ここからは外部からの入力などでの処理にするので別ブランチで入力出力からデータ変換して出力までを行えるように
class AccountControl {
  AccountService accountService = new AccountService();

  AccountDomain getAccount() {
    return accountService.getProfile();
  }

  AccountDomain putAccount() {
    return accountService.changeProfile("anne", 23);
  }
}

public record AccountDomain(
    String name,
    int age) {
}

// 先にデータを宣言してそれに伴う処理を
enum KenProfile {
  SAMPLE_USER("Ken", 20);

  private final String name;
  private final int age;

  KenProfile(String name, int age) {
    this.name = name;
    this.age = age;
  }

  public String nameValue() {
    return name;
  }

  public int ageValue() {
    return age;
  }

  /**
   * サービス側がKenProfileに大きく依存しないといけない形だった
   * public AccountDomain toDomain() {
   * return new AccountDomain(name, age);
   * }
   * 
   */
  public AccountDomain toDomain() {
    return new AccountDomain(nameValue(), ageValue());
  }
}
