# Publishing Stillword Shorts

Shorts stream over HTTPS. There are no offline downloads. The existing subscription gate protects access to the app; the catalog and public media links do not perform subscriber verification.

## First episode

1. Upload an H.264/AAC MP4 and a portrait JPEG cover to your chosen media storage/CDN. Configure the host to serve the correct content types and support HTTP byte-range requests for seeking. Do not commit video files to this repository or put them on Railway's ephemeral disk.
2. Edit `backend/data/shorts.json`. Set the chosen episode's `videoURL` to the public HTTPS MP4 or HLS (`.m3u8`) playback URL. Add `coverURL` to its story. Keep story and episode IDs stable because playback progress uses those IDs.
3. Optionally add `publishedAt` to the episode, for example `2026-12-24T09:00:00Z`. Before that time the API hides its video URL and the episode cannot be played. Omit it for immediate release.
4. Deploy the backend from `/backend` using its existing Dockerfile. No new environment variables are required.
5. Open `https://biblescrollbackend-production.up.railway.app/v1/shorts` and confirm the catalog returns JSON and the intended episode URL.
6. Open Shorts in the updated iPhone and Android apps. Tap a story cover to start its first playable episode. Check playback, seeking, sound, automatic advance, closing and resuming, and recovery after losing internet access.

## Weekly release

Upload and verify media first, then add/update the catalog and deploy. The app refreshes on opening Shorts, returning to the foreground, and pull-to-refresh. Existing installed versions with this feature do not need an App Store update for new catalog entries. Newly installing this feature does require a new app build.

All three Adam & Eve episodes use Cloudflare Stream HLS playback links. Adam & Eve is the only published story in the catalog. Add future stories to the same catalog when their media is ready. The apps show an empty state when the catalog contains no playable stories.

## Thumbnails

Stories and episodes support optional `coverURL` values. Adam & Eve uses Cloudflare-generated JPEG thumbnails, including a separate frame from each episode. Both apps display episode covers with the story cover as a fallback.

## Episode feed

Tapping a story cover opens its first playable episode full screen. Continue Watching resumes a saved episode and timestamp. On iPhone, swipe up for the next episode or down for the previous episode. The backend catalog determines series order, and an optional rating screen separates the last episode from the next series. Ratings go through `/v1/shorts/ratings`. See [the backend README](../backend/README.md) for persistent volume setup.

Use 9:16 portrait videos for the iPhone player. Any previously published 16:9 episode will be cropped to fill the display until its catalog URL points to a portrait version.
