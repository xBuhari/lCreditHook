# lCreditHook

**LeaderOS** webscripti ile çalışan Minecraft sunucuları için kredi yönetim motoru.

Spigot, Paper ve **Folia** destekler. Site tarafındaki LeaderOS kredi / mağaza veritabanına bağlanır; oyun içinden bakiye okur, yazar ve diğer eklentilere HookAPI sunar.

## Ne işe yarar?

LeaderOS panelinizdeki oyuncu kredilerini sunucuda yönetir:

- Kredi ekleme, çıkarma, ayarlama
- Bakiye görüntüleme ve geçmiş
- Mağaza sipariş kaydı (LeaderOS `Orders` şeması)
- Diğer eklentiler için API
- PlaceholderAPI ile skorboard / menü

## Gereksinimler

- Java 17 veya üzeri
- Spigot, Paper veya Folia (1.16+)
- MySQL (LeaderOS’un kullandığı veritabanı)
- PlaceholderAPI (isteğe bağlı)

## Kurulum

1. Eklentiyi derleyin: `mvn clean package`
2. `target/lCreditHook-1.0-SNAPSHOT.jar` dosyasını `plugins` klasörüne atın
3. Sunucuyu bir kez açıp kapatın
4. `plugins/lCreditHook/config.yml` içinde MySQL bilgilerini LeaderOS veritabanına göre doldurun
5. Sunucuyu tekrar başlatın

Tablo ve kolon adları varsayılan olarak LeaderOS şemasına uygundur. Farklı isimler kullanıyorsanız `config.yml` içinden değiştirebilirsiniz.

## Komutlar

Ana komut: `/lcredit` (kısa: `/lcredits`, `/lcr`)

| Komut | Ne yapar | Yetki |
|-------|----------|--------|
| `/lcredit add <oyuncu> <miktar>` | Kredi ekler | `credit.admin` |
| `/lcredit remove <oyuncu> <miktar>` | Kredi çıkarır | `credit.admin` |
| `/lcredit set <oyuncu> <miktar>` | Krediyi sabitler | `credit.admin` |
| `/lcredit view [oyuncu]` | Bakiyeyi gösterir | `credit.view` / `credit.admin` |
| `/lcredit history <oyuncu> [sayfa]` | Kredi geçmişi | `credit.admin` |
| `/lcredit reload` | Ayarları ve veritabanı bağlantısını yeniler | `credit.admin` |
| `/lcredit help` | Yardım | `credit.view` / `credit.admin` |

`remove` yerine `take` de kullanılabilir. `view` için `check` veya `bal` da geçerli.

## Yetkiler

| Yetki | Kimde | Açıklama |
|-------|-------|----------|
| `credit.admin` | op | Yönetim komutları |
| `credit.view` | herkes | Kendi bakiyesini görme |

## PlaceholderAPI

| Placeholder | Açıklama |
|-------------|----------|
| `%lcredit_balance%` | Oyuncunun kredisi (önbellekten, sunucuyu yormaz) |
| `%lcredit_bal%` | Aynı |
| `%lcredit_balance_formatted%` | Aynı kredi, büyük sayılarda kısaltılmış yazım |
| `%lcredit_balance_cache%` | Sadece önbellek; arka planda yenilemez |
| `%lcredit_balance_cache_formatted%` | Önbellek + kısaltılmış yazım |

İlk açılışta önbellek boşsa kısa süre `0` görünebilir; ardından otomatik güncellenir.

## Folia

`plugin.yml` içinde `folia-supported: true` vardır. Görevler Folia’nın async / global scheduler’ı ile çalışır. Spigot ve Paper’da klasik scheduler kullanılır.

## Ayarlar (`config.yml`)

### Bağlantı

- `credits-mysql.host`, `port`, `database`, `user`, `password`
- `credits-mysql.timezone` (örnek: `Europe/Istanbul`)
- `credits-mysql.pool.*` — bağlantı havuzu

### Hesap tablosu (LeaderOS Accounts)

| Ayar | Varsayılan |
|------|------------|
| `credits-mysql.table` | `Accounts` |
| `credits-mysql.id-column` | `id` |
| `credits-mysql.user-column` | `username` |
| `credits-mysql.realname-column` | `realname` |
| `credits-mysql.credit-column` | `credit` |

### Geçmiş

`logging.history-table` ve `logging.columns.*` — varsayılan `CreditHistory`.

### Mağaza

`store.orders-table`, `order-products-table`, `products-table` ve kolon ayarları — varsayılan LeaderOS `Orders` / `OrderProducts` / `Products`.

Eklenti güncellenince yeni ayar anahtarları mevcut dosyaya otomatik eklenir. Değişiklik sonrası `/lcredit reload` kullanın.

---

## HookAPI

Paket: `com.mbuharigkz.www.lch.api.HookAPI`

Kendi eklentinize `softdepend: [lCreditHook]` ekleyin. JAR’ı derleme sırasında bağımlılık olarak verin.

### Önemli uyarı

**Senkron** metotlar (ör. `getCredit`, `addCredit`) sunucu tick thread’inde çağrılırsa **beklemez**; `0` veya `false` döner.

Oyun içi event, komut ve menülerde **async** metotları kullanın. Async sonuçlar sunucu thread’ine güvenli şekilde döner.

### Hazır mı?

`boolean isEnabled()` — veritabanı bağlıysa `true`.

### Bakiye okuma

Senkron:

- `long getCredit(Player player)`
- `long getCredit(OfflinePlayer player)`
- `long getCredit(String playerName)`

Async (önerilen):

- `getCreditAsync(Player player, Consumer<Long> callback)`
- `getCreditAsync(OfflinePlayer player, Consumer<Long> callback)`
- `getCreditAsync(String playerName, Consumer<Long> callback)`

```java
HookAPI.getCreditAsync(player, balance -> {
    player.sendMessage("Krediniz: " + balance);
});
```

### Kredi ekleme

Senkron: `addCredit(Player|OfflinePlayer|String, long)` → `boolean`  
Async: `addCreditAsync(..., long, Consumer<Boolean>)`

Miktar 0 veya daha küçükse işlem yapılmaz. Hesap yoksa oluşturulur.

### Kredi çıkarma

Senkron: `removeCredit(...)` → `boolean`  
Async: `removeCreditAsync(..., Consumer<Boolean>)`

Bakiye yetmezse `false`. İşlem atomiktir (aynı anda iki çekim çakışmaz).

### Kredi ayarlama

Senkron: `setCredit(...)` → `boolean`  
Async: `setCreditAsync(..., Consumer<Boolean>)`

Negatif miktar kabul edilmez.

### Güvenli çekim (mağaza / ödeme)

Her zaman async:

- `safeWithdraw(Player|OfflinePlayer|String, long, Consumer<Boolean>)`

```java
HookAPI.safeWithdraw(player, 50L, success -> {
    if (!success) {
        player.sendMessage("Yetersiz kredi!");
        return;
    }
    // ürünü ver
});
```

### Mağaza siparişi (LeaderOS)

Senkron: `boolean recordStorePurchase(String playerName, int productId, int quantity, double unitPrice)`  
Async: `recordStorePurchaseAsync(..., Consumer<Boolean>)`

LeaderOS sipariş tablolarına tamamlanmış sipariş yazar.

### Son satışlar

- `getRecentStorePurchases` / `getRecentStorePurchasesAsync`
- `getRecentStorePurchasesCount` / `getRecentStorePurchasesCountAsync`
- `getStoreSalesSum` / `getStoreSalesSumAsync` (tarih aralığı, milisaniye)
- `getTotalStoreSalesSum` / `getTotalStoreSalesSumAsync`

### StorePurchaseEntry

| Metot | Anlamı |
|-------|--------|
| `getOrderId()` | Sipariş numarası |
| `getBuyer()` | Alıcı adı |
| `getProductName()` | Ürün adı |
| `getQuantity()` | Adet |
| `getTotalCredit()` | Toplam kredi |
| `getTimestamp()` | Zaman (milisaniye) |

### Örnek: LeaderOS ürün satışı

```java
import com.mbuharigkz.www.lch.api.HookAPI;

public void buy(Player player, int productId, double price) {
    if (!HookAPI.isEnabled()) {
        player.sendMessage("Kredi sistemi kapalı.");
        return;
    }

    long cost = Math.round(price);
    HookAPI.safeWithdraw(player, cost, success -> {
        if (!success) {
            player.sendMessage("Yetersiz kredi!");
            return;
        }
        HookAPI.recordStorePurchaseAsync(player.getName(), productId, 1, price, recorded -> {
            if (recorded) {
                player.sendMessage("Satın alma tamam.");
            }
        });
    });
}
```

## Derleme

```bash
mvn clean package
```

Çıktı: `target/lCreditHook-1.0-SNAPSHOT.jar`

## Yazar

mbuharigkz / BuhariDev
