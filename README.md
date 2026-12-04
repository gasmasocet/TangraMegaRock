# Tangra Mega Rock – unofficial Android player

**[English](#english) · [Български](#български)**

> **Unofficial fan project.** This is not the official Tangra Mega Rock app and is not affiliated with the station.
> **Неофициален фен проект.** Това не е официалното приложение на Тангра Мега Рок и не е свързано с радиото.

<p>
  <img src="screenshots/live.png" width="200" alt="Live">
  <img src="screenshots/podcasts.png" width="200" alt="Podcasts">
  <img src="screenshots/history.png" width="200" alt="History">
  <img src="screenshots/settings.png" width="200" alt="Settings">
</p>

*Screenshots are from the design mockup; the installed app can look slightly different.*
*Снимките са от дизайна на приложението; инсталираното приложение може да изглежда малко по-различно.*

**Download / Изтегляне:** [latest APK / последна версия](https://github.com/gasmasocet/TangraMegaRock/releases/latest)

---

## English

An Android player for **Tangra Mega Rock**, Bulgaria's rock radio station, made by a fan. It plays the live stream and the station's podcasts, keeps playing in the background, and helps you find songs you heard.

### Features

**Live radio**
- Plays the live stream in high quality, with a choice of **MP3**, **AAC** or **Ogg**. Your choice is remembered.
- Shows the show **on air now** and **up next**, plus the full **weekly schedule**.
- Reconnects by itself if the connection drops.

**Background play that stays on**
- Keeps playing with the screen off or while you use other apps, with controls in the notification, on the lock screen and on headset buttons.
- **Other apps cannot pause it.** It stops only when:
  - you press pause,
  - a phone call rings or is active (it **resumes by itself** after the call),
  - headphones are unplugged or Bluetooth headphones disconnect.

**Rewind and "Remember this song"**
- Keeps the last **5, 10, 20 or 30 minutes** of the live stream on your phone so you can rewind and listen again (MP3 and AAC). The recording is deleted when the app closes.
- **Remember this song** saves a clip of the last 1–5 minutes, with the time, the show and the host, so you can find the song later.

**Song history**
- If the stream sends song titles, every song is logged automatically with a timestamp.
- One searchable list with your remembered songs: play saved clips, add notes, and search a song on YouTube or Spotify.

**Podcasts**
- Recorded shows from radiotangra.com.
- Seek bar with **−5 min, −15 s, +15 s, +5 min**. It continues where you stopped.

**Language and time**
- Interface in **Bulgarian or English**. It follows your phone's language by default.
- Schedule in **Sofia time** or **your own local time**, with summer and winter time handled automatically.

### Install

1. On your Android phone (Android 8 or newer), open the [latest release](https://github.com/gasmasocet/TangraMegaRock/releases/latest) and tap **TangraMegaRock.apk**.
2. Allow installing from your browser when Android asks, then tap **Install**. If Play Protect warns about an unknown app, choose **Install anyway**. It warns because the app is not from the Play Store.
3. Open the app and allow notifications. They keep playback running in the background.

New versions install over the old one and keep your history.

### Build it yourself

Open the project in Android Studio and choose **Build → Build APK(s)**, or run `./gradlew assembleRelease`. Every push to `main` builds a new APK automatically with GitHub Actions and publishes it under Releases.

### Licence

The source code is free software under the **GNU General Public License v3.0** (see [LICENSE](LICENSE)). Anyone may use, study, share and change it, also commercially. If you distribute a changed version, it must stay under the GPL, with its source code available.

The Tangra Mega Rock name, logo, live stream, programmes and podcasts belong to the station and are **not** covered by this licence.

---

## Български

Android плейър за **Тангра Мега Рок**, рок радиото на България, направен от фен. Пуска потока на живо и подкастите на радиото, продължава да свири във фонов режим и помага да откриете песните, които сте чули.

### Възможности

**Радио на живо**
- Потокът на живо във високо качество, по избор **MP3**, **AAC** или **Ogg**. Изборът се запомня.
- Показва кое предаване е **в ефир сега** и какво **следва**, както и цялата **седмична програма**.
- Свързва се отново само, ако връзката прекъсне.

**Фоново слушане, което не спира**
- Свири при изключен екран и докато ползвате други приложения, с бутони в известието, на заключения екран и на слушалките.
- **Другите приложения не могат да го спрат.** Спира само когато:
  - натиснете пауза,
  - звъни или тече телефонен разговор (след разговора **продължава само**),
  - извадите кабелните слушалки или се разкачат Bluetooth слушалките.

**Връщане назад и „Запомни тази песен“**
- Пази последните **5, 10, 20 или 30 минути** от ефира на телефона, за да можете да се върнете назад и да чуете отново (MP3 и AAC). Записът се изтрива при затваряне на приложението.
- **Запомни тази песен** записва клип с последните 1–5 минути, заедно с часа, предаването и водещия, за да намерите песента по-късно.

**История на песните**
- Ако потокът изпраща заглавия, всяка песен се записва автоматично с час.
- Общ списък с търсене, заедно със запомнените песни: пускайте запазените клипове, добавяйте бележки и търсете песента в YouTube или Spotify.

**Подкасти**
- Записаните предавания от radiotangra.com.
- Лента за превъртане с **−5 мин, −15 с, +15 с, +5 мин**. Продължава оттам, докъдето сте стигнали.

**Език и час**
- Интерфейс на **български или английски**. По подразбиране следва езика на телефона.
- Програмата в **часа на София** или във **вашето местно време**, с автоматично лятно и зимно часово време.

### Инсталиране

1. На вашия Android телефон (Android 8 или по-нов) отворете [последната версия](https://github.com/gasmasocet/TangraMegaRock/releases/latest) и натиснете **TangraMegaRock.apk**.
2. Разрешете инсталиране от браузъра, когато Android попита, и натиснете **Инсталиране**. Ако Play Protect предупреди за непознато приложение, изберете **Инсталиране въпреки това**. Предупреждава, защото приложението не е от Play Store.
3. Отворете приложението и разрешете известията. Те поддържат свиренето във фонов режим.

Новите версии се инсталират върху старата и запазват историята ви.

### Сами да го компилирате

Отворете проекта в Android Studio и изберете **Build → Build APK(s)**, или пуснете `./gradlew assembleRelease`. Всяко качване в `main` автоматично създава нов APK чрез GitHub Actions и го публикува в Releases.

### Лиценз

Изходният код е свободен софтуер под **GNU General Public License v3.0** (вижте [LICENSE](LICENSE)). Всеки може да го ползва, изучава, споделя и променя, включително с търговска цел. Ако разпространявате променена версия, тя трябва да остане под GPL и с достъпен изходен код.

Името, логото, потокът на живо, предаванията и подкастите на Тангра Мега Рок са собственост на радиото и **не** са обхванати от този лиценз.
