# Roulette

[![CI](https://github.com/siberanka/Roulette/actions/workflows/ci.yml/badge.svg)](https://github.com/siberanka/Roulette/actions/workflows/ci.yml)
[![CodeQL](https://github.com/siberanka/Roulette/actions/workflows/codeql.yml/badge.svg)](https://github.com/siberanka/Roulette/actions/workflows/codeql.yml)
[![Latest release](https://img.shields.io/github/v/release/siberanka/Roulette)](https://github.com/siberanka/Roulette/releases/latest)

A production-hardened implementation of the classic casino game for Minecraft servers. It renders roulette tables without requiring a resource pack and supports Vault or PlayerPoints economies.

Minecraft sunucuları için production odaklı, güvenliği güçlendirilmiş klasik rulet eklentisi. Kaynak paketi gerektirmeden rulet masalarını gösterir; Vault veya PlayerPoints ekonomi altyapısını destekler.

The 3.3.1 reliability release hardens table exit and menu sessions, restores the croupier editor, fixes table placement and adds a bounded rotating `error.log` for production diagnostics.

3.3.1 kararlılık sürümü; masadan ayrılma ve menü oturumlarını sağlamlaştırır, kurpiyer editörünü düzeltir, masa yüksekliğini doğru konumlandırır ve production teşhisi için boyutu sınırlı dönen `error.log` ekler.

## Compatibility / Uyumluluk

- Minecraft Java Edition 1.21.x and 26.x
- Spigot/Paper, compiled against the 1.21.1 API for a shared compatibility baseline
- Java 21 for Minecraft 1.21.x; Java 25 for Minecraft 26.x
- Required plugins / Zorunlu eklentiler: PacketEvents 2.13+, Vault
- Optional / İsteğe bağlı: EssentialsX, PlaceholderAPI, PlayerPoints and supported protocol bridges

> Paper 26.1 introduced world-storage changes. Back up the entire server before upgrading. / Paper 26.1 dünya depolama biçimini değiştirdi; yükseltmeden önce sunucunun tam yedeğini alın.

## Quick start / Hızlı başlangıç

1. Install the Java version required by your server: Java 21 for 1.21.x, Java 25 for 26.x.
2. Install PacketEvents, Vault and an economy provider.
3. Put the release JAR in `plugins/`, then start the server.
4. Use `/roulette create <name> <american|european>` as an operator.

1. Sunucunuzun istediği Java sürümünü kurun: 1.21.x için Java 21, 26.x için Java 25.
2. PacketEvents, Vault ve bir ekonomi sağlayıcısı yükleyin.
3. Release JAR dosyasını `plugins/` klasörüne koyup sunucuyu başlatın.
4. OP olarak `/roulette create <isim> <american|european>` komutunu kullanın.

## Updates / Güncellemeler

The plugin checks `siberanka/Roulette` releases asynchronously. Console and online players with `roulette.update` (OP by default) are notified when a newer release exists. It never downloads or installs code automatically.

Eklenti `siberanka/Roulette` release kayıtlarını ana sunucu thread’ini bloklamadan denetler. Yeni sürüm bulunduğunda konsola ve `roulette.update` yetkili çevrim içi oyunculara (varsayılan OP) bildirim gönderir. Kod indirme veya otomatik kurulum yapmaz.

## Documentation / Dokümantasyon

Commands, permissions, configuration, security behavior, build instructions, migration notes and the premium-edition notice are documented in the **[Wiki / Türkçe ve English rehber](wiki.md)**.

Komutlar, yetkiler, yapılandırma, güvenlik davranışları, derleme, yükseltme notları ve premium sürüm bilgisi **[Wiki / Türkçe ve English rehber](wiki.md)** içinde yer alır.

## Authors / Yazarlar

- Matsubara — original project and core implementation
- SiberAnka — Minecraft 1.21.x/26.x compatibility fork, security hardening, release automation and update notifications

Licensed under the [GNU General Public License v3.0](LICENSE).
