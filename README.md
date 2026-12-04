# Tangra Mega Rock player (unofficial)

A fan-made Android player for Tangra Mega Rock. Not affiliated with the station.

## Get the app on your phone (no tools needed on your computer)

1. Sign in at github.com (a free account is enough).
2. Click **+** (top right) → **New repository**. Name it `TangraRock`, choose **Private**, click **Create repository**.
3. On the new page, click **uploading an existing file**.
4. Unzip `TangraRock.zip` on your computer, open the `TangraRock` folder, select everything inside it
   (including the hidden `.github` folder: press Ctrl+H in the file manager to show it) and drag it onto the page.
   Click **Commit changes**.
5. Open the **Actions** tab. The "Build APK" job starts by itself and takes about 5 minutes.
   (If Actions asks to be enabled, click the green button.)
6. When it shows a green tick, open your repository on your **phone**, tap **Releases**, open the newest one
   and tap **TangraMegaRock.apk**.
7. Android asks to allow installs from your browser: allow it, then tap **Install**.

Each time a changed file is uploaded to the repository, a new APK is built. It installs over the old one and keeps your history.

## Or build on your computer

Open the folder in Android Studio and choose **Build → Build APK(s)**.

## What it does

- Live stream in MP3, AAC or Ogg (high quality), reconnects by itself
- Keeps playing in the background. Other apps cannot pause it; it stops only when you press pause,
  for phone calls (and resumes after), or when headphones are disconnected
- Rewind the last 5–30 minutes (MP3 and AAC)
- "Remember this song" saves a clip of the last minutes with time and show
- Song titles from the stream are logged with timestamps, if the station sends them
- Podcasts from radiotangra.com with −5 m, −15 s, +15 s, +5 m and resume
- Bulgarian or English interface; Sofia time or your own time
