// Запускается после "cap sync": делает приложение музыкальным плеером для Android.
const fs = require('fs');
const path = require('path');

const manifest = path.join('android', 'app', 'src', 'main', 'AndroidManifest.xml');
if (!fs.existsSync(manifest)) process.exit(0);

let m = fs.readFileSync(manifest, 'utf8');

if (!m.includes('volna-player-filters')) {
  const filters = `
            <!-- volna-player-filters -->
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.APP_MUSIC" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="content" />
                <data android:scheme="file" />
                <data android:mimeType="audio/*" />
                <data android:mimeType="application/ogg" />
            </intent-filter>
`;
  m = m.replace('</activity>', filters + '        </activity>');
}

if (!m.includes('volna-player-service')) {
  const perms = `    <!-- volna-player-service -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
`;
  const service = `        <service android:name=".PlayerService" android:exported="false" android:foregroundServiceType="mediaPlayback" />
`;
  m = m.replace('<application', perms + '    <application');
  m = m.replace('</application>', service + '    </application>');
}
fs.writeFileSync(manifest, m);

const dir = path.join('android', 'app', 'src', 'main', 'java', 'app', 'volna', 'player');
fs.mkdirSync(dir, { recursive: true });
for (const f of fs.readdirSync('native')) {
  if (f.endsWith('.java')) fs.copyFileSync(path.join('native', f), path.join(dir, f));
}

// Иконка приложения и экран загрузки (картинки лежат в native/).
const res = path.join('android', 'app', 'src', 'main', 'res');
const customRes = path.join('native', 'res');
if (fs.existsSync(customRes) && fs.existsSync(res)) {
  // Адаптивную иконку по умолчанию убираем, чтобы система взяла наши PNG.
  fs.rmSync(path.join(res, 'mipmap-anydpi-v26'), { recursive: true, force: true });
  for (const d of fs.readdirSync(customRes)) {
    const target = path.join(res, d);
    fs.mkdirSync(target, { recursive: true });
    for (const f of fs.readdirSync(path.join(customRes, d))) {
      fs.copyFileSync(path.join(customRes, d, f), path.join(target, f));
    }
  }
  // Экран загрузки: подменяем все варианты drawable*/splash.png.
  for (const d of fs.readdirSync(res)) {
    if (!d.startsWith('drawable')) continue;
    const dst = path.join(res, d, 'splash.png');
    if (!fs.existsSync(dst)) continue;
    fs.copyFileSync(path.join('native', d.includes('land') ? 'splash-land.png' : 'splash-port.png'), dst);
  }
  // Android 12+: цвет фона системной заставки в тон картинке.
  const styles = path.join(res, 'values', 'styles.xml');
  if (fs.existsSync(styles)) {
    let s = fs.readFileSync(styles, 'utf8');
    if (!s.includes('windowSplashScreenBackground')) {
      s = s.replace(
        /(<style name="AppTheme\.NoActionBarLaunch"[^>]*>)/,
        '$1\n        <item name="windowSplashScreenBackground">#060336</item>'
      );
      fs.writeFileSync(styles, s);
    }
  }
}

// Постоянный ключ подписи. Без него каждая сборка подписывается новым ключом,
// Android не даёт обновить приложение поверх старого, и данные пропадают.
// Gradle берёт ключ debug-сборки из ~/.android/debug.keystore (пароль android).
const os = require('os');
const androidHome = path.join(os.homedir(), '.android');
fs.mkdirSync(androidHome, { recursive: true });
fs.copyFileSync(path.join('native', 'debug.keystore'), path.join(androidHome, 'debug.keystore'));
console.log('Android player patch applied');
