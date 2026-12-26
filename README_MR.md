# Fast TV Launcher v2.0 (Android TV)

## नवीन अपडेट्स (v2.0)
- **SD / 4:3 फुल स्क्रीन फिक्स**: `Media3 ExoPlayer` मध्ये डिफॉल्ट **`RESIZE_MODE_FILL`** सेट आहे (बाजूच्या काळ्या पट्ट्या निघतात आणि न्यूज टिकर कापला जात नाही). प्लेअरमध्ये **`↔ Fill / Fit / Zoom`** बटणही आहे.
- **कॅटेगिरी वाईज + ★ Favorite चॅनेल्स**: `★ Favorites`, `All`, `Marathi`, `Hindi`, `News`, `Entertainment`, `Sports`, `Movies`. प्रत्येक चॅनेलसमोर **`☆ / ★ Fav`** बटण आणि **Long-Press `OK`** सपोर्ट.
- **All Apps स्क्रीन**: वरची स्वच्छ पट्टी (Wi-Fi, Bluetooth, Settings, TV/Input, Refresh, घड्याळ + हवामान), Search आणि `A-Z` सोर्टसह **6-कॉलम ग्रिड**.
- **डबल घड्याळ बग फिक्स**: Home, All Apps आणि Settings वर फ्लोटिंग ओव्हरले आपआप लपते आणि फक्त Live TV / बाहेरील ॲप्स उघडल्यावर वरच्या कोपऱ्यात पारदर्शक दिसते.
- **TV / Input**: Inbuilt M3U Player + Custom IPTV ॲप्स (`Cricfy`, `Free TV`, `Live Magic IPTV` इ.) + हार्डवेअर HDMI/AV इनपुट्स.

## GitHub Actions वर APK बिल्ड कसे करायचे?
1. GitHub वरील तुमच्या repo मध्ये या सर्व फाईल्स (फोल्डर्ससह) अपलोड करा.
2. `Settings → Secrets and variables → Actions` मध्ये आधीचे `DEBUG_KEYSTORE_BASE64` कायम ठेवा (जुने अँप अनइंस्टॉल न करता अपडेट होईल).
3. `Actions` टॅबमध्ये `Build Fast TV Launcher APK` पूर्ण झाल्यावर `Fast-TV-Launcher-APK` डाउनलोड करून टीव्हीवर इन्स्टॉल करा.
