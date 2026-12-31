# Jellyfin Enhanced: Seerr requests and Activity

Two features in Glacier need a helper on your server: requesting missing
titles through Seerr (and listing or withdrawing your own requests), and the
Activity feed that shows what others watch and favorite. Both come from the
server plugin [Jellyfin Enhanced](https://github.com/n00bcodr/Jellyfin-Enhanced).
Glacier talks only to your Jellyfin server and signs in with your normal
Jellyfin account. It never talks to Seerr itself, and no Seerr login or key is
stored on the TV.

Without the plugin, or with the features switched off, nothing breaks. The
Seerr results, the Requests and Activity pages and the home rows simply do not
show.

## On the server

1. Install the Jellyfin Enhanced plugin from its project page and restart
   Jellyfin.
2. For requests: set up the Seerr connection in the plugin. The plugin holds
   the Seerr key, not Glacier.
3. For the Activity feed: use plugin version 12.3.0.0 or newer and switch on
   the Activity Feed in the plugin's settings.

Two plugin options decide who sees whose activity:

- "ActivityFeedOwnOnlyForNonAdmins": when on, people who are not admins only
  see their own entries, so nobody else shows up for them. Switch it off if
  everyone should see the whole feed.
- "Trusted users" (plugin 12.20.0.0 or newer): people on this list who are not
  admins see everyone's entries even with "ActivityFeedOwnOnlyForNonAdmins" on.

Plugin versions before 12.20.0.0 also apply "Hide reviews from hidden users" to
the feed: users the admin has hidden only appear when it is off. From 12.20.0.0
on it filters reviews only, which Glacier does not show, so hidden users'
watched and favorited entries appear regardless.

## Requests through Seerr

What you see: when you search in Glacier, the results from your library come
first. Titles that Seerr knows but your library does not have follow after
them. Only movies and shows are listed, and only those that are not in the
library already. Titles that are available or blocked in Seerr are left out.

How to request: open a Seerr result and choose "Request". For a show you pick
the seasons first. Seasons that were already requested cannot be asked for
again. Depending on the Seerr settings, a request has to be approved first.
After that the title shows up in your library by itself. If your Seerr account
has a request limit, Glacier shows "Requests left".

What it needs:

- The Jellyfin plugin is installed and connected to Seerr.
- Your Jellyfin user is linked to a Seerr user, for example by importing the
  Jellyfin users in Seerr. Glacier asks the plugin
  (`/JellyfinEnhanced/jellyseerr/user-status`) whether your user is active and
  known. A "no" is checked again after a while, so a user that the admin links
  later starts working without any change in Glacier.
- Your Seerr user may make requests. If not, Glacier says so and suggests
  asking the server admin.

This also works for accounts signed in with Quick Connect.

If anything fails, Glacier shows no Seerr results and does not show an error.
Requests that are refused say why: not allowed, no requests left for now, or
already requested.

### Your requests

Glacier also lists the requests you made, and you can withdraw them. They show
in these places.

- The page "Requests" in the top navigation. It is on by default when your user
  is linked to Seerr.
- The home row "My open requests". It is optional.
- A row in search while nothing is typed. It is optional.

Settings › Requests has one switch for each of the three. The navigation switch
and the home switch are the same as in Settings › Appearance › Navigation and in
Settings › Home, where you also change the order.

The page shows the rows "Open", "Available" and "Declined". The home row and the
search row show only the requests still waiting for approval. Open also covers
failed requests, and Declined also covers titles that were deleted or
blocklisted after the request was handled.
The list holds your latest 100 requests. Profiles with an age limit see no
requests, as with Seerr results in search.

To withdraw a request, open the title page or hold OK on a card, then confirm.

- Seerr removes the request as a whole, so all seasons of one request go
  together.
- Only the request goes. Files stay, and downloads already running in Radarr or
  Sonarr go on.
- You can request the title again, and the removed request no longer counts
  towards your limit.
- Withdrawing needs plugin 12.16.0.0 or newer. With older versions the list
  shows, but the action to withdraw does not.

## Activity

The feed shows what the people on your server watched and favorited. Glacier
uses it in these places.

- Home row "What others are watching". It can be moved or hidden in Settings ›
  Home, like the other rows. It only exists when the feed is available.
- The Activity page. It has the entry "Activity" in the top navigation, but
  only when the feed is available. The entry is on by default and can be
  hidden or moved in Settings › Appearance › Navigation. The page has the rows
  "Watched", "Favorited" and "Other users".
- A person's page, opened from "Other users". It shows "Watching now",
  "Watched" and "Favorites" for that person.
- Avatars on the cards of titles that others watched, and on the detail page a
  line saying who watched the title. The player info gets an "Activity" tab
  with one card per person.

Settings › Activity in Glacier:

- "Avatars on cards": shows who watched a title on its card.
- "Activity on the detail page": shows who watched a title on its page and in
  the player info.
- "Show activity from": pick whose activity you see. Switch off the people you
  do not want to see. Hidden people stay listed there, so you can switch them
  back on. Your own profile is never shown among the watchers.

Who sees what:

- Everything comes from the server, so what the plugin lets you see is the
  limit. See the two plugin options above. If the page is empty, Glacier
  explains that the admin has to turn on the Activity Feed and when others
  appear.
- Age limits and parental controls of the Glacier profile apply: titles that
  the profile may not see are filtered out of the feed.

Limits:

- Glacier asks for at most 200 entries at once, which is the server maximum.
- The plugin keeps 500 entries in total for all users together and drops the
  oldest. The page and a person's page therefore show recent activity only.
- Glacier keeps the feed for 30 seconds, so a new entry can take a moment to
  appear.

## When something does not show

- No Seerr results in search: is the plugin installed and connected to Seerr,
  and is your Jellyfin user linked to a Seerr user? The title may also be in
  your library already, or available in Seerr.
- No "Requests" in the navigation: is your Jellyfin user linked to a Seerr
  user, and does your profile have no age limit? Also make sure the entry was
  not switched off in Settings › Requests.
- No "Activity" in the navigation and no home row: the plugin must be version
  12.3.0.0 or newer with the Activity Feed switched on. If the server answers
  that the feed does not exist (404), Glacier leaves the feature out.
- The Activity page is empty: check "ActivityFeedOwnOnlyForNonAdmins" and
  "Trusted users" (with plugin versions before 12.20.0.0 also "Hide reviews
  from hidden users"), and check Settings › Activity › "Show activity from".
  Nothing is shown until others have watched something.
- Entries are missing: the plugin keeps only the latest 500, and parental
  controls of your profile can filter titles out.
- Settings › Appearance › Navigation: make sure the Activity entry was not
  hidden.
