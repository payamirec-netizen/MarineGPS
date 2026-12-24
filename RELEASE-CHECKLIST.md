# MarineGPS 1.0.0 release readiness

## Build and installation

- [x] RC6 baseline, build [51547134466](https://github.com/payamirec-netizen/MarineGPS/actions/runs/51547134466). All 72 tests passed, both APKs matched, and the launcher icon and signing certificate were verified.
- [x] Wreck snapshot and release dependency locks committed. Actions pinned.
- [x] RC7 [build 51549542867](https://github.com/payamirec-netizen/MarineGPS/actions/runs/51549542867). All 79 tests passed across 25 suites. Clean builds matched. Offline permissions, icon resources and signing certificate verified.
- [ ] Export a backup. Install RC7 over an older signed build on a device. Check the icon, waypoint count, tracks, settings and catches before and after the upgrade.

## Field checks

- [ ] Start navigation, open **Change destination** with at least 60 saved points, and check distance order. The current row is disabled. Choose a new point by tapping its row. Verify system Back preserves the current target.
- [ ] Scroll down, background the app, change position, and return. Confirm the nearest point appears at the top after a fresh fix. Test loss and recovery of GPS, split screen, Arabic search, and the manual return-to-nearest button.
- [ ] Check offline GNSS, compass and bearing accuracy, routes, TrackBack, recovery of interrupted recordings, and screen-off anchor alerts and notifications.
- [ ] Check catch logging and backup restore using a test copy. Restore across separate databases is not atomic.
- [ ] After field approval only, use a version code greater than all shipped candidates, set version name to 1.0.0, repeat the checks, and publish the stable release.

Historical wreck positions are not safe destinations. MarineGPS is not certified marine navigation equipment.
