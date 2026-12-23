public class layeredPractice {
  AccountControl accountControl = new AccountControl();
  AccountService accountService = new AccountService();

  void main() {
    System.out.println(accountControl.getAccount());
    System.out.println(accountService.getProfile());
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
  AccountDomain getProfile() {
    return KenProfile.SAMPLE_USER.toDomain();
  }
}

class AccountControl {
  AccountService accountService = new AccountService();

  AccountDomain getAccount() {
    return accountService.getProfile();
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
