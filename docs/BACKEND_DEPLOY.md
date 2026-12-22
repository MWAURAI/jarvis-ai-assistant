# Deploy the JARVIS backend

The backend is a small Node.js server. It keeps your AI API key secret, checks the app's access token, adds your memories to the prompt and forwards the conversation to **Anthropic Claude** or **OpenAI**.

## Option A: Render (recommended, free tier)

You need: a GitHub account with this repository, a [Render](https://render.com) account (sign in with GitHub), and an API key from [Anthropic](https://console.anthropic.com/settings/keys) or [OpenAI](https://platform.openai.com/api-keys).

1. Open **https://render.com/deploy?repo=https://github.com/MWAURAI/jarvis-ai-assistant** (or in Render click **New › Blueprint** and pick **jarvis-ai-assistant**).
2. Sign in with GitHub if asked. Render reads [`render.yaml`](../render.yaml) and proposes a web service called **jarvis-backend**.
3. Fill in the values it asks for:
   * `ANTHROPIC_API_KEY`: your Claude key (leave blank if using OpenAI)
   * `OPENAI_API_KEY`: your OpenAI key (leave blank if using Claude)
   * `OWNER_NAME`: optional, e.g. `Ian`
4. Click **Apply**. The first deploy takes 2–4 minutes.
5. Open the service › **Environment** and copy **`APP_ACCESS_TOKEN`** (Render generated a random one for you). This is the access token you paste into the app.
6. Copy the service URL from the top of the page, e.g. `https://jarvis-backend-ab12.onrender.com`. This is the backend URL for the app.
7. Check it works: open `https://<your-url>/health` in a browser. You should see `{"status":"ok", ...}`.

**To use OpenAI instead of Claude**, set `AI_PROVIDER=openai` in the Environment tab and save; Render redeploys automatically. You can switch back at any time.

**Free tier note:** the server sleeps after 15 minutes without requests, and the first request after that takes up to about 50 seconds. The app waits up to 90 seconds. Upgrading to Render's cheapest paid plan removes the delay.

## Environment variables

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `APP_ACCESS_TOKEN` | yes | – | Shared secret the app sends. At least 16 random characters. |
| `AI_PROVIDER` | no | `anthropic` | `anthropic` or `openai` |
| `ANTHROPIC_API_KEY` | if anthropic | – | Claude API key |
| `ANTHROPIC_MODEL` | no | `claude-sonnet-5-5` | Any Claude model your key can use |
| `OPENAI_API_KEY` | if openai | – | OpenAI API key |
| `OPENAI_MODEL` | no | `gpt-4o-mini` | Any chat model your key can use |
| `OWNER_NAME` | no | – | Your name, so JARVIS can address you |
| `ASSISTANT_NAME` | no | `JARVIS` | |
| `MAX_OUTPUT_TOKENS` | no | `600` | Keeps spoken answers short |
| `RATE_LIMIT_PER_MINUTE` | no | `30` | Requests per minute per client |
| `AI_TIMEOUT_MS` | no | `60000` | |

Generate a token yourself (for non-Render hosts):

```bash
node -e "console.log(require('crypto').randomBytes(24).toString('base64url'))"
```

## Option B: Railway, Fly.io or your own server (Docker)

```bash
cd backend
docker build -t jarvis-backend .
docker run -d --name jarvis -p 8080:8080 \
  -e AI_PROVIDER=anthropic \
  -e ANTHROPIC_API_KEY=sk-ant-... \
  -e APP_ACCESS_TOKEN=<random-token> \
  --restart unless-stopped jarvis-backend
```

The app requires **HTTPS**. On your own server put it behind a reverse proxy with a certificate, e.g. Caddy:

```
jarvis.example.com {
    reverse_proxy localhost:8080
}
```

## Run locally (development)

```bash
cd backend
cp .env.example .env      # fill in the keys; .env is git-ignored
npm install
npm test
npm start
```

Because the app only accepts `https://` addresses, test the phone against a deployed backend, or expose your local server with an HTTPS tunnel such as `cloudflared tunnel --url http://localhost:8080`.

## API

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/health` | none | Liveness check |
| GET | `/api/ping` | Bearer token | Used by the app's **Test connection** button (does not call the AI) |
| POST | `/api/chat` | Bearer token | `{ messages: [{role, content}], memories: [string], timezone }` → `{ reply, memories: [string], model }` |

## Security checklist

* Keys are only in Render's environment settings (or your server's environment), never in git or the app.
* Rotate `APP_ACCESS_TOKEN` if your phone is lost: change it in Render, then enter the new value in the app.
* Set a monthly spending limit in the Anthropic or OpenAI console.
