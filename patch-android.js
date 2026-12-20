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
  fs.writeFileSync(manifest, m);
}

const dir = path.join('android', 'app', 'src', 'main', 'java', 'app', 'volna', 'player');
fs.mkdirSync(dir, { recursive: true });
fs.copyFileSync(path.join('native', 'MainActivity.java'), path.join(dir, 'MainActivity.java'));
console.log('Android player patch applied');
