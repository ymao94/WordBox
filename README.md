# WordBox Android App

WordBox is an Android app that stores every word you add with its input timestamp and shows the words due for review each day using an Ebbinghaus-style forgetting curve.

## Features

- Add words quickly from the main screen.
- Persist every word locally with:
  - original input datetime
  - last reviewed datetime
  - next due datetime
  - review stage
- Daily review list of words that are due now.
- `Reviewed` action schedules the next revisit using spaced intervals.
- Daily notification reminder at 8:00 AM when due words exist.
- Optional AI sentence generation (Groq) for today's due words.
- Three-tab UI (`Review`, `Words`, `Settings`).
- API key is edited in `Settings` and can stay hidden.
- Target/home language settings control generation language behavior.
- Word list backup and restore via JSON file (`Settings` tab), including timestamps and review progress.

## Ebbinghaus-style intervals

The app uses day intervals for each review stage:

`0, 1, 2, 4, 7, 15, 30, 60`

A new word is due immediately (stage `0`).
After each review, it advances to the next stage and is scheduled for the corresponding future day.

## Tech stack

- Kotlin
- Jetpack Compose (UI)
- Room (local database)
- WorkManager (daily reminder)
- Groq OpenAI-compatible Chat Completions API via OkHttp

## Groq setup

Configure in app `Settings` tab:

1. Set target language and home language.
2. Click `Edit API key` to reveal API fields.
3. Set API key, base URL, and model.
4. Tap `Save settings`.

You can also prefill defaults in `local.properties` (do not commit secrets):

```properties
GROQ_API_KEY=your_real_key
GROQ_BASE_URL=https://api.groq.com/openai/v1
GROQ_MODEL=llama-3.1-8b-instant
```

If no API key is set, the app will still run but AI sentence generation is disabled.

## Backup and Restore Word List

In app `Settings` tab:

1. Tap `Save List` and choose where to store the backup file.
2. Later (including after reinstall), tap `Load List` and pick that backup file.

Loading a backup replaces the current word table with the backup content.

## Open and run

1. Open this folder in Android Studio.
2. Let Android Studio sync the Gradle project.
3. Run on an emulator or Android device.
