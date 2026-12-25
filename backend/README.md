# Verse analysis backend

## Railway deployment

Create a separate backend service connected to this repository. Set Root Directory to `/backend`. Bible data is bundled in `backend/data/`.
Remove any old `RAILWAY_DOCKERFILE_PATH` variable, or set it to `Dockerfile`. Leave custom
build/start commands empty. Add `APP_ENV=production`, `HOST=0.0.0.0`,
`GEMINI_API_KEY`, `GEMINI_MODEL`, and `DEMO_API_TOKEN` from your private local
configuration using Railway Variables. Railway supplies PORT. Never commit `.env`.
Use `/health` as the healthcheck path, deploy, then Generate Domain. Check `/health`
and set the debug app's AI_BACKEND_URL to the generated HTTPS domain, with the same
AI_BACKEND_DEMO_TOKEN. Rebuild the debug app to apply those settings.

The backend uses a shared app token, without user authentication or server-side subscription verification. Request limits are per process (ten per minute, three concurrent generations). The token can be extracted from a distributed app; it is not proof of purchase. The Docker image copies only the server and Bible files, not secrets.

Local development server using Python 3, with no package dependencies. AI responses are freshly generated, never cached or written to disk. The app sends a verse ID and translation; the server loads the passage and context from the bundled Bible files in `backend/data/`. Notes and bookmarks stay on the phone.

## Run locally

Local `.env` and Xcode configuration have been created from the existing local Gemini configuration. Secrets remain gitignored. Start from the project root:

```sh
python3 backend/server.py
```

For another developer, copy `.env.example` to `.env`, supply the Gemini key and a random demo token, and put that same demo token in `Config/Backend.local.xcconfig`:

```xcconfig
AI_BACKEND_URL = http:/$()/localhost:8787
AI_BACKEND_DEMO_TOKEN = your_random_demo_token
```

Simulator uses localhost. For a physical iPhone, connect Mac and iPhone to the same Wi-Fi. Set `HOST=0.0.0.0` in `.env`, change the Xcode URL to `http:/$()/YOUR-MAC-NAME.local:8787`, allow the Mac firewall connection and the iPhone local-network permission, then rebuild. Only do this on a trusted local network. Stop the server when finished.

`GET /health` reports availability. `POST /v1/analysis` requires the demo bearer token and JSON such as `{"verseID":"JOH.3.16","translation":"KJV"}`. Failed Gemini requests return a generic 503; the app displays its existing unavailable message. Limits: ten requests per minute across the local demo and three concurrent generations. No automatic retry or duplicate billing from retries.

## Debug paywall bypass

In Xcode: Product → Scheme → Edit Scheme → Run → Arguments → Arguments Passed On Launch. Add these arguments:

```
-dev-skip-paywall
-onboarding.reconnect.completed YES
```

The first grants app access only in DEBUG builds, without modifying RevenueCat entitlement state. The second skips onboarding. Remove both to test onboarding and purchases normally. Neither grants backend subscription access or creates a purchase. Release builds ignore the bypass.

## Release app configuration

Set `AI_BACKEND_URL` to the Railway HTTPS URL and `AI_BACKEND_DEMO_TOKEN` to the same value as Railway's `DEMO_API_TOKEN` in ignored `Config/Backend.release.local.xcconfig`. Debug builds use `Config/Backend.local.xcconfig`. Both builds send the shared token. The Gemini key stays on the server. Release builds require HTTPS and retain no development paywall bypass. No cloud sync is required.

When updating bundled Bible text, copy the matching iOS JSON files into `backend/data/` as well. These are server copies of the same public Bible datasets.

## Shorts series ratings

`POST /v1/shorts/ratings` accepts JSON containing `storyID`, `rating` (integer 1–5), and `feedbackID` (UUID generated on the device). It stores private feedback only; ratings do not change ranking, recommendations or displayed review scores. Repeated submissions with the same feedback ID update its rating. No Apple Account, email or Screen Time data is submitted.

In Railway, attach a **Volume** to the backend service with mount path `/data`. Set `SHORTS_RATINGS_DIR=/data` (also the Docker default). Keep one replica for this SQLite deployment. The entrypoint prepares volume permissions and runs the server as nobody. Do not put the database inside `backend/data`, which contains the read-only catalog and Bible resources. Without a volume, container-local ratings will be lost on redeploy. Back up the volume before destructive service changes.

For local development use `SHORTS_RATINGS_DIR=./backend/runtime` or omit it in development. Production requests return 503 if no storage directory is configured. The app shows an error and retry when a rating has not been saved. Only successful server acknowledgements show the thank-you message. The route uses the same public, account-free model as the Shorts catalog.
