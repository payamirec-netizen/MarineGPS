# MarineGPS 1.0.0-RC7

Release candidate for field testing, version code 27. The application ID remains `com.marinegps.app`.

## Changing destination

- Select a saved waypoint with one tap on its row. The current destination is labelled and cannot be selected again. Back returns to navigation without changing it.
- Search names, notes and categories, including Arabic category labels. The picker omits invalid coordinates. Management, import and delete actions stay in Waypoints.
- The picker shares the main list's return-to-nearest behavior. While browsing, an ordinary GPS update keeps the user's position in the list. A new visible session or a recovered GPS fix returns to the nearest match when no search or scroll is in progress.
- Keep the RC6 adaptive sailboat icon and the RC5 GPS accuracy display, including split-screen behavior. No database migration or additional permissions.

## Before field use

Export a backup, then install the signed APK over your existing version. Verify saved data and device behavior using the [release checklist](RELEASE-CHECKLIST.md). Anchor monitoring is an aid. Historical wreck positions are not safe destinations. Backup restore across separate databases is not atomic.
