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

All three Adam & Eve episodes now have Cloudflare Stream HLS playback links: The Garden of Eden, The Serpent’s Temptation, and The Fall of Mankind. Other stories remain planned entries without video links. Replace planned titles/episode groupings as the films are produced. Captions can be embedded as selectable subtitle tracks in the media; separate caption URL delivery is not implemented yet.
