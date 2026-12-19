# Retrofit, OkHttp, kotlinx.serialization, Hilt, Room ve Tink kendi tüketici kurallarını taşır.
# Tip güvenli navigasyon rotaları kotlinx.serialization ile serileştirilir.
-keep @kotlinx.serialization.Serializable class com.profins.** { *; }
# Tip güvenli navigasyon, rota argümanı olan enum'ları sınıf adıyla (Class.forName) bulur.
# Adları değişirse uygulama açılışta çöker (ör. LegalDocument). Profins enum'larının adları korunur.
-keep enum com.profins.** { *; }
