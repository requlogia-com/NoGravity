# NoGravity

NoGravity, Minecraft Java Edition 1.21.11 sunucularında blokların düşmesini ve su/lav yayılımını ayrı ayrı kısıtlayan bir eklentidir. Java 21 hedefler ve Paper API kullanır.

## Kurulum

1. `NoGravity-1.0.0.jar` dosyasını sunucunun `plugins/` dizinine kopyalayın.
2. Sunucuyu başlatın. `plugins/NoGravity/config.yml` ilk açılışta oluşturulur.
3. Dünya ve materyal listelerini düzenleyin. `/nogravity reload` komutuyla uygulayın.
4. `/nogravity status <dünya>` ile dünyada uygulanan ayarları kontrol edin.

Kaynak koddan derlemek için JDK 21 ve Maven ile `mvn clean verify` çalıştırın. JAR, `target/NoGravity-1.0.0.jar` yolunda oluşur. Paper API derleme bağımlılığıdır ve JAR içine paketlenmez.

## Komutlar ve yetkiler

| Komut | Yetki | Varsayılan erişim |
| --- | --- | --- |
| `/nogravity`, `/nogravity help` | Herkese açık | Herkes |
| `/nogravity reload` | `nogravity.reload` | Operatör |
| `/nogravity status [world]` | `nogravity.status` | Operatör |
| `/nogravity version` | `nogravity.version` | Herkes |

`nogravity.admin` üç komut yetkisini de verir ve varsayılan olarak operatörlerde açıktır. Yardım ve sekme önerileri gönderenin yetkilerini kullanır. Dünya argümanı verilmezse oyuncu bulunduğu dünyayı, konsol ise yüklü dünyaların tamamını görür.

## Yapılandırma

- Varsayılan ayarlarda her iki modül de `survival` adlı dünya hariç tüm dünyalarda aktiftir. Dünya listeleri, Bukkit dünya adlarını büyük/küçük harf ayrımı yapmadan eşleştirir.
- Dünya modu `ALL` tüm dünyaları, `WHITELIST` yalnızca `enabled-worlds` listesini, `BLACKLIST` ise `disabled-worlds` listesi dışındaki dünyaları kapsar.
- Su ve lav için `INHERIT`, `fluid-flow.worlds` ayarını kullanır. Açıkça verilen dünya modu bu filtreyi ilgili sıvı için değiştirir. `fluid-flow.enabled: false` her iki sıvıyı da devre dışı bırakır.
- Materyal adları `RED_SAND` veya `minecraft:red_sand` biçiminde yazılabilir. Blok yer çekiminde `AUTO` API ile tespit edilen düşebilir blokları kapsar. `WHITELIST` yalnızca verilen blokları kapsar ve `BLACKLIST` verilen blokları otomatik tespit kümesinden çıkarır.
- Sıvılarda materyal filtresi akışın çıktığı bloğa uygulanır. Su için `AUTO` normal suyu, waterlogged blokları ve su taşıyan su bitkilerini kapsar. Örneğin `whitelist: [WATER]` normal suyu kapsar ve waterlogged kaynakları kapsam dışında bırakır.
- `horizontal: true` yatay, `vertical: true` dikey yayılmayı engeller. `status` etkin dünya filtresini ve yön ayarlarını gösterir.
- Eksik ayarlar paketlenmiş varsayılanları kullanır. Geçersiz YAML, yanlış değer türü, geçersiz mod veya bilinmeyen blok materyali reload'u reddeder ve konsola ilgili ayarı yazar. Son başarılı ayarlar çalışmaya devam eder. İlk açılışta geçerli ayar yüklenemezse eklenti devre dışı kalır.
- `settings.debug: true` ayar yükleme ve dünya yaşam döngüsü özetlerini açar. Komut mesajları `messages` bölümünden ve `&` renk kodlarıyla düzenlenebilir.

## Kullanılan olaylar

| Olay | Neden kullanılıyor |
| --- | --- |
| `EntityChangeBlockEvent` | Paper, vanilla düşüş başlarken kaynak bloğu değiştirmeden ve düşen entity'yi dünyaya eklemeden önce bu olayı çağırır. NoGravity yalnızca bu ilk geçişi iptal eder. Yere inen düşen blokların son yerleşimine müdahale etmez. |
| `BlockFromToEvent` | Paper, yatay veya dikey sıvı yayılımını hedef bloğu değiştirmeden önce bu olayla bildirir. NoGravity kaynak materyalini ve yönünü kontrol eder. Ejderha yumurtası ışınlanması da aynı olayı kullanır ve sıvı kontrolünden geçmez. |
| `WorldLoadEvent`, `WorldUnloadEvent` | Dünya politikasını yükleme anında hesaplar ve başarılı kaldırma anında UUID'yi önbellekten siler. |

Paper, `BlockPhysicsEvent` olayını bazı zincirlerde yalnızca kök blok için çağırır. Genel fizik iptali piston, redstone ve komşu blok davranışını etkileyebileceği için NoGravity bu olayı dinlemez. `EntitySpawnEvent` ise düşüş yolunda kaynak blok kaldırıldıktan sonra çalışabilir. `FluidLevelChangeEvent` olayına müdahale edilmediğinden mevcut akıntılar seviyelerini değiştirebilir, çekilebilir ve vanilla koşullarında yeni kaynak bloğa dönüşebilir.

Paper kaynakları ve API belgeleri [FallingBlockEntity](https://github.com/PaperMC/Paper/blob/ver/1.21.11/paper-server/patches/sources/net/minecraft/world/entity/item/FallingBlockEntity.java.patch), [FlowingFluid](https://github.com/PaperMC/Paper/blob/ver/1.21.11/paper-server/patches/sources/net/minecraft/world/level/material/FlowingFluid.java.patch), [BlockPhysicsEvent](https://jd.papermc.io/paper/1.21.11/org/bukkit/event/block/BlockPhysicsEvent.html), [BlockFromToEvent](https://hub.spigotmc.org/javadocs/bukkit/org/bukkit/event/block/BlockFromToEvent.html), [Material.hasGravity](https://jd.papermc.io/paper/1.21.11/org/bukkit/Material.html#hasGravity()).

## Bilinen sınırlamalar

- Paper 1.21.11, aşağı doğru yayılım iptal edildiğinde aynı yayılma adımını sonlandırabilir. Bu nedenle yalnızca dikey engelleme seçildiğinde, aşağısı açık olan kaynak o adımda yatay da akmayabilir. Altı kapalı bir kaynağın yatay akışı, yatay engelleme kapalıysa devam eder.
- Ayarlar sonraki vanilla olaylarına uygulanır. Reload mevcut blokları, kaynakları veya entity'leri taramaz. Ayarlar gevşetildiğinde daha önce iptal edilen güncellemenin yeniden denenmesi için vanilla bir güncelleme gerekebilir.
- Patlamalar doğrudan isabet eden blokları yok edebilir. Yer çekimi koruması patlamadan sağ çıkan bloklara uygulanır.
- Sıvıların doğrudan yerleştirilmesi, kovayla alınması ve kaynakların bitişik temastan dolayı obsidyen, kırıktaş veya bazalta dönüşmesi vanilla davranışıdır. Sonsuz su, mevcut akan bir blokta kaynak dönüşümünün koşulları sağlandığında çalışır. Boş hedefe yeni akış, yön filtresi açıksa engellenir.
- Bir eklenti fizik uygulamadan doğrudan blok yazabilir veya kendi düşen blok entity'sini oluşturabilir. NoGravity, vanilla düşüş geçişi olayı geldiğinde koruma uygular. Dünya düzenleme aracının doğrudan blok değişiklikleri eklentinin kapsamı dışındadır.
- Başka bir eklenti daha sonra olayın iptal durumunu değiştirebilir.

## Testler ve performans

Yerel testler Java 21.0.12 ile Paper 1.21.11 build 132, Purpur 1.21.11 build 2568 ve Leaf 1.21.11 build 179 üzerinde çalıştırıldı.

| Kapsam | Sonuç |
| --- | --- |
| Destek kaldırma, desteksiz yerleştirme, çakıl yığını, beton tozu, örs, ejderha yumurtası ve şüpheli bloklar | Üç sunucuda geçti |
| Piston ve redstone, TNT ile desteğin kaldırılması, düşen entity veya yeni item oluşmaması | Üç sunucuda geçti |
| Su ve lav yönleri, waterlogged kaynak, dispenser ile bırakma ve toplama, su/lav teması, sonsuz kaynak ve eski akıntının çekilmesi | Üç sunucuda geçti |
| Bağımsız dünya ve materyal filtreleri, modülleri kapatma, başarılı ve hatalı reload | Üç sunucuda geçti |
| Chunk kaldırma ve yeniden yükleme, sunucuyu yeniden başlatınca kum ve su kaynağının korunması | Paper'da geçti |
| Çalışma sırasında dünya yükleme ve kaldırma, reload sonrası listener sayısının tek kalması, kapalı modülün listener'ının kaldırılması | Paper'da geçti |
| Minecraft istemcisiyle desteksiz kum yerleştirme, oyuncu kovaları, komut yetkileri ve sekme önerileri | Paper'da geçti |
| `//set sand` ile oluşturulan blokların destek kaldırılınca yerinde kalması | Paper + WorldEdit 7.4.0 ve Purpur + FAWE 2.16.3 üzerinde geçti |

Ryzen 5 7500F üzerinde yapılan yoğunluk testi her turda 2.304 kum bloğu, 2.304 su kaynağı ve 1.024 lav kaynağıyla başladı. Paper'ın 100 tick'lik sprintinden sonra raporlanan sunucu ortalamasının medyanı, üç turda iki modül açıkken **0,10 ms/tick**, kapalıyken **2,30 ms/tick** oldu. Bu ölçüm, düşen entity ve akış işi engellendiğinde toplam sunucu yükünün nasıl değiştiğini gösterir. Listener CPU maliyeti ve RAM tüketimi ayrıca profillenmedi.

Eklentide periyodik iş veya chunk/entity taraması bulunmaz. Yoğun olaylarda UUID tabanlı `HashSet` ve materyal için `EnumSet` kontrolleri kullanılır. Waterlogged tespiti, yalnızca su filtresini geçen ve doğrudan tanınmayan kaynakta blok verisini okur. Devre dışı modüllerin fizik listener'ları kayıtlı kalmaz.

RCON doğrulaması için temiz ve geçici bir 1.21.11 sunucusu kullanın. Betikler test koordinatlarındaki dünyayı değiştirir. `NOGRAVITY_RCON_PASSWORD` ortam değişkenini yerel RCON parolasına ayarlayın ve aşağıdaki komutlarda yapılandırma yolunu test sunucusuna göre verin.

```powershell
python tests/paper_smoke.py --port 25577 --config "plugins/NoGravity/config.yml" --chunk-cycle
python tests/paper_stress.py --port 25577 --config "plugins/NoGravity/config.yml"
```

