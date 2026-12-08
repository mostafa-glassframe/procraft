# Play Console data safety: the answers, and where each one comes from

Fill this in on the Play Console side; nothing here is submitted by the repository. Each answer is
taken from what the app actually does, with the evidence beside it.

## Does your app collect or share any of the required user data types?

**No.** ProCraft collects no data and shares no data.

Evidence: no analytics, crash-reporting, advertising or attribution SDK is present in the build
(grep of the app's dependencies and sources finds none); there is no account system and no server;
the only network code in the app is the plugin platform's HTTP call, which runs only for a plugin the
user installed and enabled with Restricted mode off (android/app/src/main/java/.../canvas/AndroidPluginPlatform.kt).

## Is all of the user data collected by your app encrypted in transit?

Not applicable: no data is transmitted by the app.

## Do you provide a way for users to request that their data is deleted?

Not applicable: the app holds no data on any server. Everything it stores is on the device, and
uninstalling removes the app's own storage.

## Data types to leave unchecked

Location, personal info, financial info, health, messages, photos and videos, audio, files and docs,
calendar, contacts, app activity, web browsing, app info and performance, device or other IDs: all
unchecked, because the app collects none of them. Note that a drawing the user exports to their own
storage is not "collection" in Play's sense: it never leaves the device through the app.

## Permissions declared, and why

- `android.permission.CAMERA`: the scan feature. Requested at the moment the user taps scan, never
  at startup. The camera hardware feature is declared not required, so devices without a camera can
  still install.
- `android.permission.INTERNET`: for plugins the user enables, as above.
- `android.permission.WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"`: only so Android 8 and 9 can
  save into the shared Pictures and Movies folders. It is not requested on later versions.

## Content rating questionnaire, in short

No user-generated content is shared through the app, no social features, no ads, no purchases, no
location sharing. The app draws and exports files the user chooses.

## Store listing text that claimed too much, now fixed

`fastlane/metadata/android/en-US/full_description.txt` used to end with: "ProCraft has no ads, no
tracking and no internet access: the app doesn't ask for the internet permission." The first half is
true; the last clause was not, because the manifest declares `android.permission.INTERNET` for
plugins, and Play shows declared permissions on the listing. It now reads: "ProCraft has no ads and
no tracking. The app itself never goes online; the internet permission is there only for plugins you
turn on yourself." (commit 0d8c105f)
