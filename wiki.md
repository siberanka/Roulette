# Roulette Wiki

[← README](README.md) · [Releases](https://github.com/siberanka/Roulette/releases) · [Issues](https://github.com/siberanka/Roulette/issues)

This document is the detailed English and Turkish operations guide for the SiberAnka fork.

Bu belge SiberAnka fork’unun ayrıntılı İngilizce ve Türkçe kullanım/yönetim rehberidir.

## 1. Requirements / Gereksinimler

| Component / Bileşen | Requirement / Gereksinim |
|---|---|
| Minecraft | Java Edition 1.21.x and 26.x |
| Server | A current Paper or Spigot build for the selected Minecraft line |
| Java | Java 21 on 1.21.x; Java 25 on 26.x |
| Required plugins | PacketEvents 2.13+, Vault, a Vault-compatible economy provider |
| Optional plugins | PlayerPoints, EssentialsX, PlaceholderAPI, ViaVersion family, Geyser, CMI, Multiverse-Core |

Paper 26.1 changed world storage and cannot be safely downgraded after conversion. Always stop the server and take a full backup before upgrading.

Paper 26.1 dünya depolama yapısını değiştirmiştir ve dönüşümden sonra güvenli downgrade mümkün değildir. Yükseltmeden önce sunucuyu durdurup tam yedek alın.

## 2. Installation / Kurulum

English (choose one supported line):

1. Install Java 21 for Minecraft 1.21.x, or Java 25 for Minecraft 26.x; verify with `java -version`.
2. Install a current Paper/Spigot build from the same Minecraft line.
3. Install PacketEvents, Vault and an economy plugin.
4. Copy `Roulette-3.3.1.jar` into `plugins/`.
5. Start the server once, review generated YAML files, then restart after editing.

Türkçe (desteklenen sürüm hatlarından birini seçin):

1. Minecraft 1.21.x için Java 21 veya Minecraft 26.x için Java 25 kurup `java -version` ile doğrulayın.
2. Seçtiğiniz Minecraft sürüm hattına ait güncel Paper/Spigot build’ini kurun.
3. PacketEvents, Vault ve bir ekonomi eklentisi yükleyin.
4. `Roulette-3.3.1.jar` dosyasını `plugins/` klasörüne kopyalayın.
5. Sunucuyu bir kez başlatın, oluşan YAML dosyalarını düzenleyin ve yeniden başlatın.

## 3. Commands / Komutlar

| Command | Permission | Açıklama / Description |
|---|---|---|
| `/roulette` | `roulette.help` | Yardım sayfasını gösterir / Shows help |
| `/roulette create <name> <american\|european>` | `roulette.create` | Masa oluşturur / Creates a table |
| `/roulette delete <name>` | `roulette.delete` | Masa siler / Deletes a table |
| `/roulette reload` | `roulette.reload` | Yapılandırmayı güvenli biçimde yeniler / Safely reloads configuration |
| `/roulette sessions` | `roulette.sessions` | Oturum geçmişini açar / Opens session history |
| `/roulette map` | `roulette.map` | Test/ödül haritası üretir / Creates a voucher map |
| `/roulette force <slot>` | `roulette.force` | Kazanan slotu zorlar / Forces the winning slot |

`create` anchors the model at the block containing the administrator's feet; looking up or at a high block no longer creates the table above the player.

`create`, modeli yöneticinin ayaklarının bulunduğu bloğa sabitler; yukarıya veya yüksek bir bloğa bakmak artık masayı oyuncunun üstünde oluşturmaz.

Table names are restricted to 1–32 ASCII letters, digits, `_` and `-`. This prevents YAML path manipulation and ambiguous names.

Masa adları 1–32 karakterle ve yalnızca ASCII harf, rakam, `_`, `-` ile sınırlandırılmıştır. Bu kural YAML yol manipülasyonunu ve belirsiz adları önler.

## 4. Permissions / Yetkiler

- `roulette.admin`: all administrative permissions; defaults to OP.
- `roulette.help`: command/help access; enabled by default.
- `roulette.delete.others`: delete another owner’s table.
- `roulette.edit`: edit owned tables/croupiers; defaults to OP.
- `roulette.edit.others`: edit tables owned by another player; defaults to OP.
- `roulette.swapchair`: bypass the `swap-chair` restriction.
- `roulette.update`: receive GitHub release notifications; defaults to OP.

`roulette.admin` tüm yönetim yetkilerini kapsar ve varsayılan olarak OP kullanıcılarına verilir. Güncelleme bildirimleri için yalnızca `roulette.update` yeterlidir.

## 5. Update checker / Güncelleme denetimi

Default configuration:

```yaml
update-checker:
  enabled: true
  repository: "siberanka/Roulette"
  notify-ops: true
  interval-hours: 6
  timeout-seconds: 8
```

The repository value accepts only `owner/repository` syntax and requests only `api.github.com`. Responses are size-limited, time-limited and parsed without executing content. Checks run in a bounded worker pool; player/world APIs are handled on the server thread. The checker informs admins but never downloads or replaces the plugin.

Repository değeri yalnızca `sahip/depo` biçimini kabul eder ve istekler sadece `api.github.com` adresine gider. Yanıt boyutu ve süre sınırlandırılmıştır; içerik çalıştırılmaz. Kontrol sınırlı işçi havuzunda yapılır, oyuncu/dünya API işlemleri ana sunucu thread’ine aktarılır. Sistem yalnızca bildirim gönderir; eklentiyi indirmez veya değiştirmez.

## 6. Security and stability / Güvenlik ve kararlılık

- Custom GUIs are identified by their unique `InventoryHolder` session, not title text.
- GUI clicks and drags are fail-closed; bottom-inventory transfers, number-key swaps and synthetic drag clicks are rejected.
- Commands, GUI actions and client packet entry points are rate-limited per player.
- Join, bet and refund flows use server-side transaction locks; refunds are idempotent.
- Entity interaction reach and world are revalidated on the server thread.
- Malformed/NaN vehicle inputs are normalized before use.
- Network and database work use bounded executors and size/time limits.
- Bukkit player, world, hologram and inventory operations remain on the server thread.
- Open Roulette menus and pending tasks are closed/cancelled during shutdown or reload.
- Database statements containing player/session data use prepared parameters; schema identifiers are allowlisted.

Bu kontroller; çift tıklama/drag dupe girişimlerini, çift bakiye işlemlerini, paket spam’ini, uzak entity etkileşimini, bozuk hareket verisini, sınırsız görev kuyruğunu ve reload sırasında açık kalan menüleri hedefler. Belirsiz durumda varsayılan davranış reddetmektir.

### Error log / Hata günlüğü

Roulette warnings, caught exceptions, plugin-owned server stack traces and worker failures are written to `plugins/Roulette/error.log`. The active file rotates to `error.1.log`, `error.2.log`, and so on; both file size and archive count are bounded.

Roulette uyarıları, yakalanan istisnalar, eklenti kaynaklı sunucu stack trace’leri ve worker hataları `plugins/Roulette/error.log` dosyasına yazılır. Aktif dosya `error.1.log`, `error.2.log` biçiminde döndürülür; hem dosya boyutu hem arşiv adedi sınırlıdır.

```yaml
error-logging:
  max-size-mb: 5
  retained-files: 3
  capture-warnings: true
```

Bir destek kaydı paylaşmadan önce oyuncu adları ve sunucuya özel verileri gözden geçirin. Döndürme sınırı dosya başınadır; varsayılan ayar aktif dosyaya ek olarak en fazla üç arşiv tutar.

## 7. Main configuration / Temel yapılandırma

- `economy-provider`: `Vault` or `PlayerPoints`.
- `render-distance`: table/NPC packet render distance.
- `sessions.limit`: retained database sessions (`-1` is unlimited).
- `sessions.keep-victories`: keeps winning records when pruning.
- `move-interval`: chip/chair input cooldown; minimum 200 ms.
- `swap-chair`: global chair-swap setting; permission can override.
- `experimental`: enables experimental display/input features.

Item, sound, hologram, menu, payout and model settings remain documented inline in the generated `config.yml`, `chips.yml` and model YAML files.

Eşya, ses, hologram, menü, ödeme ve model seçenekleri oluşturulan `config.yml`, `chips.yml` ve model YAML dosyalarında satır içi açıklamalarla belgelenmiştir.

## 8. Building and testing / Derleme ve test

```bash
java -version   # Java 21 or newer
mvn --batch-mode --no-transfer-progress clean verify
```

The source targets Java 21 bytecode so the same JAR can run on Java 21-based 1.21.x servers and Java 25-based 26.x servers. The build enforces Java 21+ and Maven 3.9+, runs JUnit tests, shades required libraries and produces `target/Roulette-3.3.1.jar`. GitHub Actions verifies the build on both JDK 21 and JDK 25 and runs CodeQL analysis.

Kaynak Java 21 bytecode hedefler; böylece aynı JAR Java 21 kullanan 1.21.x sunucularda ve Java 25 kullanan 26.x sunucularda çalışabilir. Derleme Java 21+ ve Maven 3.9+ koşulunu zorunlu tutar, JUnit testlerini çalıştırır, gerekli kütüphaneleri shade eder ve `target/Roulette-3.3.1.jar` üretir. GitHub Actions derlemeyi JDK 21 ve JDK 25 üzerinde doğrular, ayrıca CodeQL analizi çalıştırır.

## 9. Upgrade checklist / Yükseltme kontrol listesi

1. Stop the server; never replace JARs while running.
2. Back up worlds, `plugins/Roulette/` and the economy database.
3. Update Java, server, PacketEvents and Vault first.
4. Replace Roulette, start the server and inspect startup logs.
5. Test one table with a low-value economy account before reopening to players.
6. Confirm OP update notifications and disable them in config if centrally managed.

1. Sunucuyu durdurun; çalışan sunucuda JAR değiştirmeyin.
2. Dünyaları, `plugins/Roulette/` klasörünü ve ekonomi verisini yedekleyin.
3. Önce Java, sunucu, PacketEvents ve Vault’u güncelleyin.
4. Roulette JAR’ını değiştirip başlangıç loglarını kontrol edin.
5. Oyunculara açmadan önce düşük bakiyeli test hesabıyla bir masa deneyin.
6. OP güncelleme bildirimlerini doğrulayın; merkezi yönetiliyorsa config’den kapatın.

## 10. Premium edition notice / Premium sürüm bilgisi

The original developer also publishes a feature-expanded premium edition on [BuiltByBit](https://builtbybit.com/resources/roulette.77010/) and [Polymart](https://polymart.org/product/8472/roulette). The upstream free resource remains available on [Spigot](https://www.spigotmc.org/resources/roulette.82197/). This fork focuses on Minecraft 1.21.x/26.x compatibility, security and operational maintenance; it does not claim premium-only features.

Orijinal geliştirici, daha geniş özellik setine sahip premium sürümü [BuiltByBit](https://builtbybit.com/resources/roulette.77010/) ve [Polymart](https://polymart.org/product/8472/roulette) üzerinde yayımlar. Upstream ücretsiz kaynak [Spigot](https://www.spigotmc.org/resources/roulette.82197/) üzerinde bulunur. Bu fork Minecraft 1.21.x/26.x uyumluluğu, güvenlik ve operasyonel bakıma odaklanır; premium özellikleri içerdiğini iddia etmez.

## 11. Support / Destek

Report reproducible problems through [GitHub Issues](https://github.com/siberanka/Roulette/issues). Include the exact Minecraft/Paper build, Java version, PacketEvents version, startup log and reproduction steps. Remove tokens, database files and player-sensitive data before attaching logs.

Tekrarlanabilir sorunları [GitHub Issues](https://github.com/siberanka/Roulette/issues) üzerinden bildirin. Minecraft/Paper build numarası, Java ve PacketEvents sürümü, başlangıç logu ve tekrar adımlarını ekleyin. Token, veritabanı ve oyuncu açısından hassas verileri paylaşmadan önce temizleyin.
