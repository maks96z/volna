package app.volna.player;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

public class PlayerService extends Service {
  static PlayerService instance;
  private static final String CHANNEL = "volna_player";
  private static final int NOTIF_ID = 4711;

  private MediaSession session;
  private String title = "";
  private String artist = "";
  private boolean playing = false;
  private long pos = 0;
  private long dur = 0;
  private int hue = 265;
  private Bitmap art;
  private int artHue = -1;

  @Override
  public IBinder onBind(Intent intent) {
    return null;
  }

  @Override
  public void onCreate() {
    super.onCreate();
    instance = this;
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(CHANNEL, "Плеер", NotificationManager.IMPORTANCE_LOW);
      ch.setShowBadge(false);
      ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
    }
    session = new MediaSession(this, "Volna");
    session.setCallback(new MediaSession.Callback() {
      @Override
      public void onPlay() {
        MainActivity.cmd("play");
      }

      @Override
      public void onPause() {
        MainActivity.cmd("pause");
      }

      @Override
      public void onSkipToNext() {
        MainActivity.cmd("next");
      }

      @Override
      public void onSkipToPrevious() {
        MainActivity.cmd("prev");
      }

      @Override
      public void onSeekTo(long p) {
        MainActivity.cmd("seek:" + p);
      }
    });
    session.setActive(true);
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent != null) {
      if (intent.hasExtra("title")) {
        update(intent.getStringExtra("title"), intent.getStringExtra("artist"),
            intent.getBooleanExtra("playing", false), intent.getLongExtra("pos", 0),
            intent.getLongExtra("dur", 0), intent.getIntExtra("hue", 265));
      } else if (intent.getStringExtra("cmd") != null) {
        MainActivity.cmd(intent.getStringExtra("cmd"));
      }
    }
    return START_NOT_STICKY;
  }

  void update(String t, String a, boolean p, long position, long duration, int h) {
    title = t == null ? "" : t;
    artist = a == null ? "" : a;
    playing = p;
    pos = position;
    dur = duration;
    hue = h;
    session.setMetadata(new MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
        .putLong(MediaMetadata.METADATA_KEY_DURATION, dur)
        .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art())
        .build());
    long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO;
    session.setPlaybackState(new PlaybackState.Builder()
        .setActions(actions)
        .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos,
            playing ? 1f : 0f, SystemClock.elapsedRealtime())
        .build());
    Notification n = build();
    if (playing) {
      if (Build.VERSION.SDK_INT >= 29) {
        startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
      } else {
        startForeground(NOTIF_ID, n);
      }
    } else {
      stopForeground(false);
      ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(NOTIF_ID, n);
    }
  }

  private Notification build() {
    Notification.Builder b = Build.VERSION.SDK_INT >= 26
        ? new Notification.Builder(this, CHANNEL)
        : new Notification.Builder(this);
    Intent open = new Intent(this, MainActivity.class);
    open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent content = PendingIntent.getActivity(this, 0, open,
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    b.setSmallIcon(android.R.drawable.ic_media_play)
        .setContentTitle(title)
        .setContentText(artist)
        .setLargeIcon(art())
        .setContentIntent(content)
        .setOngoing(playing)
        .setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .addAction(android.R.drawable.ic_media_previous, "Назад", act("prev", 1))
        .addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
            playing ? "Пауза" : "Играть", act(playing ? "pause" : "play", 2))
        .addAction(android.R.drawable.ic_media_next, "Далее", act("next", 3))
        .setStyle(new Notification.MediaStyle()
            .setMediaSession(session.getSessionToken())
            .setShowActionsInCompactView(0, 1, 2));
    return b.build();
  }

  private PendingIntent act(String cmd, int code) {
    Intent i = new Intent(this, PlayerService.class);
    i.putExtra("cmd", cmd);
    return PendingIntent.getService(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  private Bitmap art() {
    if (art == null || artHue != hue) {
      int s = 256;
      art = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(art);
      c.drawColor(Color.HSVToColor(new float[] {hue, 0.6f, 0.22f}));
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setShader(new RadialGradient(s * 0.28f, s * 0.22f, s * 0.65f,
          Color.HSVToColor(new float[] {hue, 0.65f, 0.95f}), Color.TRANSPARENT, Shader.TileMode.CLAMP));
      c.drawRect(0, 0, s, s, p);
      p.setShader(new RadialGradient(s * 0.78f, s * 0.84f, s * 0.65f,
          Color.HSVToColor(new float[] {(hue + 60) % 360, 0.7f, 0.82f}), Color.TRANSPARENT, Shader.TileMode.CLAMP));
      c.drawRect(0, 0, s, s, p);
      artHue = hue;
    }
    return art;
  }

  @Override
  public void onTaskRemoved(Intent rootIntent) {
    stopForeground(true);
    stopSelf();
    super.onTaskRemoved(rootIntent);
  }

  @Override
  public void onDestroy() {
    instance = null;
    if (session != null) {
      session.setActive(false);
      session.release();
    }
    super.onDestroy();
  }
}
