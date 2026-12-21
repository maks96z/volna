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

// Постоянный ключ подписи: без него каждая сборка подписывается новым ключом,
// Android не даёт обновить приложение поверх старого, и данные пропадают.
const gradle = path.join('android', 'app', 'build.gradle');
if (fs.existsSync(gradle)) {
  fs.copyFileSync(path.join('native', 'debug.keystore'), path.join('android', 'app', 'debug.keystore'));
  let g = fs.readFileSync(gradle, 'utf8');
  if (!g.includes('volna-signing')) {
    g = g.replace(/^android \{/m, `android {
    // volna-signing
    signingConfigs {
        debug {
            storeFile file('debug.keystore')
            storePassword 'android'
            keyAlias 'androiddebugkey'
            keyPassword 'android'
        }
    }`);
    fs.writeFileSync(gradle, g);
  }
}
console.log('Android player patch applied');
