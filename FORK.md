# twilio_voice: self-managed Android fork

Fork of [twilio_voice](https://github.com/cybex-dev/twilio_voice) 0.5.0 (MIT licence, see `LICENSE`).

## What changed (Android only)

The original plugin registers a *managed* Telecom phone account, so Android shows calls in the
system dialer (for example the Samsung Phone app). This fork registers a **self-managed** account
so the Flutter app shows its own call screens.

- `types/TelecomManagerExtension.kt`: the phone account uses `CAPABILITY_SELF_MANAGED` under a new
  id (`<app name>-selfmanaged`); the old managed account is unregistered. Account checks look the
  account up directly (self-managed accounts are not in `callCapablePhoneAccounts`).
  `isOnCall` uses `isInCall`.
- `service/TVConnection.kt`: connections set `PROPERTY_SELF_MANAGED`. Incoming connections
  implement `onShowIncomingCallUi()` and clear the notification on answer, reject, miss or end.
- `service/IncomingCallNotifier.kt` (new): ringing, full-screen `CallStyle` notification with
  Answer / Decline that opens the app.
- `TwilioVoicePlugin.kt`: when the app opens from that notification it shows over the lock
  screen and, after Answer, answers the ringing call.
- `AndroidManifest.xml`: adds `USE_FULL_SCREEN_INTENT`.

iOS, macOS and web are unchanged. The Dart API is unchanged.

## Side effects

- Calls no longer appear in the system dialer or its call log.
- No "calling account" needs switching on in phone settings.
