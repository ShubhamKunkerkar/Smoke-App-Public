# Smoke App

An Android app that supports people who are quitting smoking. It combines an AI coaching chatbot, optional voice craving detection and personalised risk predictions.

This was a final-year project by a team of three.

## What it does

- **Coach:** a chatbot that stays on smoking cessation and remembers lasting facts, such as a user's triggers.
- **Voice craving detection (opt-in):** listens in the background, detects speech that suggests a craving and sends a supportive notification.
- **Predictions:** compares a general model with one adapted to the user's first day of data.
- **Home:** cigarette logging, a weekly view, streaks and progress.
- **Tools:** diary, breathing exercises, reasons to quit, and people to talk to.

## Architecture

```
                    Android app (Kotlin, Jetpack Compose)
                 /                  |                    \
        chatbot server         voice server         prediction server
          (FastAPI)              (FastAPI)          (separate repository)
          /       \                  |                    |
     Supabase    Gemini    VAD > Whisper > MiniLM     adapted model
```

The servers run in Docker containers on Azure Container Apps. The app is split into feature modules, each with an `api` and an `impl` part.

| Folder | Contents |
|---|---|
| `app/` | App shell and navigation |
| `feature/` | Home, tools, chatbot, login, settings and prediction screens |
| `core/voice/` | Background listening, and the voice server in `src/main/python/` |
| `core/chatbot/` | Chatbot server: sign-in, questionnaire, chat, memory and home data |
| `core/designsystem/` | Shared UI components |

## How the chatbot handles long conversations

Each prompt contains the user's long-term profile, a summary of older messages and the most recent messages word for word. Older messages are summarised in batches of eight, after the reply has been sent, so the user doesn't wait for it.

## Voice detection results

Measured on 1,000 labelled phrases (500 cravings, 500 not) at the threshold used in the app:

| Precision | Recall | F1 |
|---|---|---|
| 0.774 | 0.960 | 0.857 |

It catches 96% of the cravings in this set, but about 1 in 4 alerts is a false alarm. The same phrases were used to choose the threshold, and they were generated from templates, so results on real speech may be lower. See [how the threshold was chosen](docs/voice-threshold.md).

## Who built what

**Shubham Kunkerkar:** integration. Connected the chatbot and voice features to the Android app, built login and the questionnaire (app and API), split the chatbot backend into modules, and added the home data endpoints and the deployment check script.

**Teammates:** the voice detection pipeline and background listening, the first version of the chatbot server, the tools and prediction screens, and the automated Azure deployment.

## Running it

**Chatbot server** (needs a Gemini API key and a Supabase project with the app's tables):

```
cd core/chatbot
pip install -r requirements.txt
cp .env.example .env      # then fill in your own values
uvicorn main:app --port 8050
```

**Voice server:**

```
cd core/voice/src/main/python
docker build -t voice-server .
docker run -p 8080:8000 voice-server
```

Set `API_KEY` on the server before exposing it to the internet; without it, `/analyze` is open to anyone. The app sends the value of `API_KEY` in `VoiceApi.kt`, which is empty here. A key stored in an app can be extracted, so treat it as basic protection only.

**Android app:** open the project in Android Studio (minimum Android 10). The server addresses are placeholders ending in `example.com`; replace them with your own by searching for `server.example.com`.

## Known limitations

- The database schema and the prediction server are not included here.
- The app allows unencrypted HTTP for local testing. Restrict this before a real release.
- The craving notification cooldown is set to one minute for testing.
- This is a student project, not a medical device.
