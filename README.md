# Tangra Mega Rock – fan-made Android player

**[English](#english) · [Български](#български)**

> **Fan-made project.** Not the official Tangra Mega Rock app and not affiliated with the station.
> **Фен проект.** Това не е официалното приложение на Тангра Мега Рок и не е свързано с радиото.

<p>
  <img src="screenshots/live.png" width="190" alt="Live">
  <img src="screenshots/podcasts.png" width="190" alt="Podcasts">
  <img src="screenshots/history.png" width="190" alt="History">
  <img src="screenshots/settings.png" width="190" alt="Settings">
</p>
<p><img src="screenshots/lockscreen.png" width="480" alt="Lock-screen card"></p>

*Screenshots are from the design mockup; the installed app can look slightly different.*
*Снимките са от дизайна на приложението; инсталираното приложение може да изглежда малко по-различно.*

**Download / Изтегляне:** [latest APK / последна версия](https://github.com/gasmasocet/TangraMegaRock/releases/latest)

---

## English

An Android player for **Tangra Mega Rock**, Bulgaria's rock radio station, made by a fan. It plays the live stream and the station's podcasts, keeps playing in the background, and helps you find songs you heard.

### Features

**Live radio**
- Plays the live stream in high quality: **MP3** (compatible), **AAC** (clearer sound) or **Ogg**. Your choice is remembered.
- The logo glows softly in yellow and **pulses with the music**: the glow gets a little brighter on beats and the logo moves slightly closer. No microphone or permission is used; the app only measures its own sound.
- **Hold the logo for 1.5 seconds** to open radiotangra.com.
- Shows the show **on air now** and **up next**.
- Reconnects by itself if the connection drops.

**Weekly schedule, always current**
- Read live from radiotangra.com, in Bulgarian or English, with the station's real dates. Nothing is built into the app, so programme changes show up automatically.
- **Sofia time** or **your local time**: switching only changes the times, never the order of the shows.
- In English, Bulgarian show and host names are written in Latin letters.
- Without internet, the schedule from your last visit is shown.

**Background play that stays on**
- Keeps playing with the screen off or while you use other apps, with controls in the notification, on the lock screen and on headset buttons.
- **Other apps cannot pause it.** It stops only when:
  - you press pause,
  - a phone call rings or is active (it **resumes by itself** after the call),
  - headphones are unplugged or Bluetooth headphones disconnect.

**Lock-screen card**
- While music plays, the lock screen shows the app's own card: the logo in a warm spotlight, the current show at the bottom, and two glowing buttons, **Remember this song** and **play/pause**.
- Swipe up or tap outside the card to unlock. It can be switched off in Settings. On Android 14 and newer, Android asks for permission once.

**Rewind and "Remember this song"**
- Keeps the last **5, 10, 20 or 30 minutes** of the live stream on your phone so you can rewind and listen again (MP3 and AAC). **Back to live** returns to the live broadcast. The recording is deleted when the app closes.
- **Remember this song** saves a clip of the last 1–5 minutes, with the time, the show and the host, so you can find the song later.

**Song history**
- If the stream sends song titles, every song is logged automatically with a timestamp.
- One searchable list with your remembered songs: play saved clips, add notes, and search a song on YouTube or Spotify.

**Podcasts**
- Recorded shows read live from radiotangra.com, in Bulgarian or English. The list refreshes when the app starts or the language changes, at most once a day.
- Seek bar with **−5 min, −15 s, +15 s, +5 min**. It continues where you stopped.

**Language and look**
- Interface in **Bulgarian or English** (chosen in Settings). It follows your phone's language at first.
- Black and Tangra yellow throughout, with the logo as the app icon.

### Install

1. On your Android phone (Android 8 or newer), open the [latest release](https://github.com/gasmasocet/TangraMegaRock/releases/latest) and tap **TangraMegaRock.apk**.
2. Allow installing from your browser when Android asks, then tap **Install**. If Play Protect warns about an unknown app, choose **Install anyway**. It warns because the app is not from the Play Store.
3. Open the app and allow notifications. They keep playback running in the background.

New versions install over the old one and keep your history. Each new build replaces the previous release.

### Build it yourself

Open the project in Android Studio and choose **Build → Build APK(s)**, or run `./gradlew assembleRelease`. Every push to `main` builds a new APK with GitHub Actions and publishes it under Releases.

### Licence

The source code is free software under the **GNU General Public License v3.0** (see [LICENSE](LICENSE)). Anyone may use, study, share and change it, also commercially. If you distribute a changed version, it must stay under the GPL, with its source code available.

The Tangra Mega Rock name, live stream, programmes and podcasts belong to the station and are **not** covered by this licence.

---

## Български

Android плейър за **Тангра Мега Рок**, рок радиото на България, направен от фен. Пуска потока на живо и подкастите на радиото, продължава да свири във фонов режим и помага да откриете песните, които сте чули.

### Възможности

**Радио на живо**
- Потокът на живо във високо качество: **MP3** (съвместим), **AAC** (по-чист звук) или **Ogg**. Изборът се запомня.
- Логото свети меко в жълто и **пулсира с музиката**: сиянието става малко по-силно в ритъма, а логото леко се приближава. Не се използва микрофон и не се иска разрешение; приложението измерва само собствения си звук.
- **Задръжте пръст върху логото 1,5 секунди**, за да отворите radiotangra.com.
- Показва кое предаване е **в ефир сега** и какво **следва**.
- Свързва се отново само, ако връзката прекъсне.

**Седмична програма, винаги актуална**
- Чете се на живо от radiotangra.com, на български или английски, с истинските дати на радиото. Нищо не е вградено в приложението, така че промените в програмата се появяват автоматично.
- **Час в София** или **вашето местно време**: превключването сменя само часовете, никога реда на предаванията.
- На английски българските имена на предавания и водещи се изписват на латиница.
- Без интернет се показва програмата от последното ви посещение.

**Фоново слушане, което не спира**
- Свири при изключен екран и докато ползвате други приложения, с бутони в известието, на заключения екран и на слушалките.
- **Другите приложения не могат да го спрат.** Спира само когато:
  - натиснете пауза,
  - звъни или тече телефонен разговор (след разговора **продължава само**),
  - извадите кабелните слушалки или се разкачат Bluetooth слушалките.

**Карта на заключения екран**
- Докато свири музика, заключеният екран показва собствена карта на приложението: логото в топъл прожектор, текущото предаване отдолу и два светещи бутона, **Запомни тази песен** и **пусни/пауза**.
- Плъзнете нагоре или докоснете извън картата, за да отключите. Може да се изключи от Настройки. На Android 14 и по-нов Android пита за разрешение веднъж.

**Връщане назад и „Запомни тази песен“**
- Пази последните **5, 10, 20 или 30 минути** от ефира на телефона, за да можете да се върнете назад и да чуете отново (MP3 и AAC). **Обратно на живо** връща към ефира. Записът се изтрива при затваряне на приложението.
- **Запомни тази песен** записва клип с последните 1–5 минути, заедно с часа, предаването и водещия, за да намерите песента по-късно.

**История на песните**
- Ако потокът изпраща заглавия, всяка песен се записва автоматично с час.
- Общ списък с търсене, заедно със запомнените песни: пускайте запазените клипове, добавяйте бележки и търсете песента в YouTube или Spotify.

**Подкасти**
- Записаните предавания се четат на живо от radiotangra.com, на български или английски. Списъкът се обновява при стартиране на приложението или смяна на езика, най-много веднъж на ден.
- Лента за превъртане с **−5 мин, −15 с, +15 с, +5 мин**. Продължава оттам, докъдето сте стигнали.

**Език и визия**
- Интерфейс на **български или английски** (избира се в Настройки). В началото следва езика на телефона.
- Черно и жълтото на Тангра навсякъде, с логото като икона на приложението.

### Инсталиране

1. На вашия Android телефон (Android 8 или по-нов) отворете [последната версия](https://github.com/gasmasocet/TangraMegaRock/releases/latest) и натиснете **TangraMegaRock.apk**.
2. Разрешете инсталиране от браузъра, когато Android попита, и натиснете **Инсталиране**. Ако Play Protect предупреди за непознато приложение, изберете **Инсталиране въпреки това**. Предупреждава, защото приложението не е от Play Store.
3. Отворете приложението и разрешете известията. Те поддържат свиренето във фонов режим.

Новите версии се инсталират върху старата и запазват историята ви. Всяка нова версия заменя предишната.

### Сами да го компилирате

Отворете проекта в Android Studio и изберете **Build → Build APK(s)**, или пуснете `./gradlew assembleRelease`. Всяко качване в `main` създава нов APK чрез GitHub Actions и го публикува в Releases.

### Лиценз

Изходният код е свободен софтуер под **GNU General Public License v3.0** (вижте [LICENSE](LICENSE)). Всеки може да го ползва, изучава, споделя и променя, включително с търговска цел. Ако разпространявате променена версия, тя трябва да остане под GPL и с достъпен изходен код.

Името, потокът на живо, предаванията и подкастите на Тангра Мега Рок са собственост на радиото и **не** са обхванати от този лиценз.
