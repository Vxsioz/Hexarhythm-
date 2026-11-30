# Hexarhythm extension directory

Hexarhythm supports declarative provider packages. A package describes public HTTPS API endpoints or a small list of public HTTPS radio streams. The app performs the requests itself; downloaded extension code is never executed.

## Featured providers

- **Radio Paradise** — commercial-free, listener-supported radio. Basic listening does not require registration. The current directory entry exposes the Main Mix as a continuous live stream, not an on-demand track catalogue.
- **Radio Browser** — free community-maintained directory of internet radio stations. No listener account is required to search the directory. Individual stations control their own content, advertising, and stream availability; Hexarhythm does not label these stations ad-free.

## Installing

Open **Extensions → Discover Providers**, review the provider description and permissions, then choose **Install**. An installed provider is enabled immediately and can be disabled or uninstalled at any time. The user can also import a declarative JSON manifest.

Third-party manifests cannot request account credentials, playback-control permissions, or execute downloaded code. Stream and artwork URLs must use public HTTPS hosts. Search responses are bounded.

## Catalogue matching

Catalogue metadata and playable audio are separate. Hexarhythm can search enabled stream-capable providers for an equivalent recording. An exact ISRC match is strongest; without ISRC, normalized title and artist must match closely and known durations must be compatible. Weak matches are rejected. A candidate must still belong to an enabled provider with audio-stream permission and a valid public HTTPS URL. Metadata matching never grants playback rights.

## Provider claims and restrictions

Ad-free and no-account labels are shown only for entries curated in the Hexarhythm directory after checking the provider's published information. A provider cannot make itself ad-free simply by setting a field in an imported manifest.

Hexarhythm does not remove advertisements from other services, bypass paid tiers, evade sign-in requirements, or circumvent DRM. Providers are responsible for their own content rights and service terms.

## Sources checked for the initial directory

- Radio Paradise describes itself as commercial-free and listener-supported, and its FAQ says registration is not required to listen: https://radioparadise.com/about/ and https://apps.radioparadise.com/rp3.php?name=Help
- Radio Paradise publishes stream links for external media players: https://beta.radioparadise.com/rp3.php?file=links&name=Listen
- Radio Browser documents a free public API for use in apps: https://api.radio-browser.info/ and https://docs.radio-browser.info/
