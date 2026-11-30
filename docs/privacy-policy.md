# Privacy Policy for Counting Edge: Card Counter

Effective date: December 1, 2026

Counting Edge: Card Counter ("the app") is provided by the developer of this app ("we", "us", "our"). This Privacy Policy explains how data is handled when you use the app.

## Summary

- The app does not require account creation.
- The app does not run its own backend server.
- Core app usage is local to your device. Session data and practice results are stored only on your device.
- The app makes no network connections, on Android, Windows or Mac.

## Data We Handle

### Data you provide

- In-app gameplay inputs (for example, selected cards, table rules, and counting system choices).

### Data stored on device

The app saves your current session on your device so it can resume where you left off after the app is closed or restarted. This includes:

- Running count, shoe state, and the recent cards you entered
- Selected table rules
- Selected counting system

It also keeps your practice results so the Practice Stats screen can show your progress:

- For each finished drill: when it finished, the counting system, its length and speed, the time it took, the correct count and the count you entered
- For each finished deviation quiz round: when it finished, the counting system, your score and the hands you got wrong

Where it is stored:

- Android: in the app's private SharedPreferences storage, which other apps can't read. It is excluded from Android cloud backup and device-to-device transfer.
- Windows: in two small text files in `%APPDATA%\CountingEdge` (usually `C:\Users\<you>\AppData\Roaming\CountingEdge`).
- Mac: in two small text files in `~/Library/Application Support/CountingEdge`.

The app never sends this data anywhere. On Windows and Mac the files belong to your user account like other documents in your home folder, so your computer's own backups (such as Time Machine) may include them.
We do not operate a remote database for this data.

## How Data Is Used

Data is used to:

- provide card-counting training functionality
- maintain your current session, including resuming it after an app restart
- show your drill and quiz progress over time
- render strategy guidance and related UI state locally on device

## Data Sharing

We do not sell your personal information. We do not run a backend service that stores personal account data.

## Data Retention

Session data stays on your device until you reset it in the app, clear the app's data in Android settings, or uninstall the app. Reset clears the count and shoe state but keeps your selected system and table rules; clearing app data or uninstalling removes everything.

Practice results stay on your device until you tap Clear stats on the Practice Stats screen, clear the app's data, or uninstall the app. The app keeps at most the latest 500 drills and 500 quiz rounds and drops older ones.

On Windows and Mac, Reset and Clear stats work the same way, but uninstalling the app leaves its saved files in place so a reinstall keeps your progress. Delete the `CountingEdge` folder listed above to remove them.

## Security

We rely on the standard security of your operating system (Android, Windows or macOS). No method of transmission or storage is 100% secure.

## Children's Privacy

The app is not directed to children under 13. If you believe a child provided data inappropriately, contact us and we will review and address the request where possible.

## Your Rights

Depending on your location, you may have rights regarding access, deletion, correction, and consent withdrawal.

## Third-Party Policies

- Google Privacy Policy: https://policies.google.com/privacy

## Changes to This Policy

We may update this policy from time to time. Updates will be posted at this URL with a revised effective date.

## Contact

For privacy questions, open an issue at [github.com/vectorlogic-dev/card-counter/issues](https://github.com/vectorlogic-dev/card-counter/issues) or use the contact method listed at [blackjackcounter.app](https://blackjackcounter.app).
