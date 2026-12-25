# Publishing Stillword Shorts

Shorts stream over HTTPS. There are no offline downloads. The existing subscription gate protects access to the app; the catalog and public media links do not perform subscriber verification.

## First episode

1. Upload an H.264/AAC MP4 and a portrait JPEG cover to your chosen media storage/CDN. Configure the host to serve the correct content types and support HTTP byte-range requests for seeking. Do not commit video files to this repository or put them on Railway's ephemeral disk.
2. Edit `backend/data/shorts.json`. Set the chosen episode's `videoURL` to the public HTTPS MP4 or HLS (`.m3u8`) playback URL. Add `coverURL` to its story. Keep story and episode IDs stable because playback progress uses those IDs.
3. Optionally add `publishedAt` to the episode, for example `2026-12-24T09:00:00Z`. Before that time the API hides its video URL. Omit it for immediate release. A null video URL displays Coming soon.
4. Deploy the backend from `/backend` using its existing Dockerfile. No new environment variables are required.
5. Open `https://biblescrollbackend-production.up.railway.app/v1/shorts` and confirm the catalog returns JSON and the intended episode URL.
6. Run the updated iPhone app and open Shorts. Tap a story, then its playable episode. Check starting, seeking, sound, closing/resuming, loss of connectivity, and recovery.

## Weekly release

Upload and verify media first, then add/update the catalog and deploy. The app refreshes on opening Shorts, returning to the foreground, and pull-to-refresh. Existing installed versions with this feature do not need an App Store update for new catalog entries. Newly installing this feature does require a new app build.

All three Adam & Eve episodes now have Cloudflare Stream HLS playback links: The Garden of Eden, The Serpent’s Temptation, and The Fall of Mankind. Adam & Eve is the only published story in the catalog. Placeholder stories have been removed. Add future stories here when ready; the app has no built-in story list or Coming soon presentation switch. Captions can be embedded as selectable subtitle tracks in the media; separate caption URL delivery is not implemented yet.

## Thumbnails

Stories and episodes support optional `coverURL` values. Adam & Eve uses Cloudflare-generated JPEG thumbnails, including a separate frame from each episode. The app displays episode covers with the story cover as a fallback. Cloudflare thumbnail URLs were verified as accessible on December 22, 2026. The live Railway endpoint was still serving the old placeholder catalog at that check; deploy the updated backend catalog before testing.

## Episode feed

Tapping a story cover opens episode 1 full screen. Continue Watching resumes its saved episode and timestamp. Swipe vertically to move one episode at a time. The backend catalog determines series order, and a series rating screen separates the last episode from the next series. When no further series is published, the feed shows an end-of-library message. A rating is optional; if submitted, it is saved through `/v1/shorts/ratings` and is never used for recommendations or public scores. See backend/README.md for persistent volume setup.

Videos retain their original aspect ratio without cropping. 16:9 films remain supported; produce 9:16 films for full-height portrait playback.
