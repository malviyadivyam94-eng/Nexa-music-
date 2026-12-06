import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.nexamusic.app',
  appName: 'NEXA MUSIC',
  webDir: 'dist',
  bundledWebRuntime: false,
  backgroundColor: '#100D1D',
  server: {
    androidScheme: 'https',
    cleartext: false
  },
  android: {
    allowMixedContent: false,
    backgroundColor: '#100D1D',
    captureInput: true,
    webContentsDebuggingEnabled: false
  },
  plugins: {
    SplashScreen: {
      launchAutoHide: true,
      backgroundColor: '#100D1D',
      androidScaleType: 'CENTER_CROP',
      showSpinner: false
    },
    StatusBar: {
      style: 'DARK',
      backgroundColor: '#100D1D',
      overlaysWebView: false
    },
    // Background playback & Android MediaSession lock-screen/Bluetooth audio controls
    CapacitorMusicControls: {
      enableBackgroundAudio: true,
      notificationChannelName: 'Nexa Music Playback',
      notificationChannelImportance: 2
    }
  }
};

export default config;
