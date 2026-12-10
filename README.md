# Frame Slideshow

A fork of [Slideshow](https://github.com/ScreamingHawk/android-slideshow) by Michael Standen,
tuned for old tablets used as **digital picture frames**. The original app is no longer
maintained; this fork keeps it building with current tools and adds a few frame-specific
features. Installs alongside the original (application ID `dev.karlitos.frameslideshow`).

Download the APK from [Releases](../../releases). Works on Android 4.4 and newer.

## What's new in this fork

- **Resume after standby**: the slideshow continues when the screen turns back on (the original
  stops at the current image and shows the delete/share bar).
- **Show new pictures right away**: the folder is watched while the show runs; newly added
  pictures are shown next, without restarting. Works with any source (e.g.
  [LocalReceive](https://github.com/karlitos/localreceive), FTP, USB). Detection is a cheap
  check of the folders' modification time on every slide.
- **Clock overlay** (optional), following the system 12/24-hour setting.
- The **input lock** (long press during the show) is remembered across restarts.
- Build moved to Android Gradle Plugin 8 and AndroidX; CI builds signed releases.

All new options are in Settings → *Picture frame*. For an unattended frame, also enable
*Start in last location* and *Start Automatically*.

---

# Original README: Android Slideshow
A simple slideshow application for your mobile.

<a href="https://f-droid.org/repository/browse/?fdid=link.standen.michael.slideshow" target="_blank">
	<img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="80"/>
</a>
<a href="https://play.google.com/store/apps/details?id=link.standen.michael.slideshow" target="_blank">
	<img src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png" alt="Get it on Google Play" height="80"/>
</a>

## Description
Now you can view files on your devices with ease!

Quickly browse through your file system for the directory you want to view, click an image and the slideshow will automatically begin.

Great for showing off those vacation photos without having to scroll.

## Controls

There are a couple hidden controls when using a slideshow. 

**Swipe left / right** to change to next / previous image.

**Single tap** to start / stop the slideshow.

**Long press during the slideshow** to disable user input. This is handy when you don't want grandma to accidentally stop the slideshow when she is dusting the device. 

**Double tap** to pause the slideshow without showing the details panel.

## Features
* Select any directory on your phone
* Automatically begins playing slideshow
* Tap to pause, then tap to resume
* Swipe left and right to skip
* Delete and share images from within the slideshow
* Sequential, reversed or random display order
* Configurable slideshow delay
* Show / hide hidden files
* Show image details (dimensions, size, modified date) from within the slideshow
* Enable navigation to the root of the device
* Picture in picture support on the latest devices
* Much much more! Check the settings page!

## Un-Features
* No sign up
* No internet connection
* No requests to rate the app
* No trial periods
* No paid upgrades

## Upcoming Features and Feature Requests
All planned enhancements are here: https://github.com/ScreamingHawk/android-slideshow/labels/enhancement

A number of requested features have been added!
[Request yours](https://github.com/ScreamingHawk/android-slideshow/issues/new) today!

## Credits
[Michael Standen](https://michael.standen.link)

This software is provided under the [MIT License](https://tldrlegal.com/license/mit-license) so it's free to use so long as you give me credit.

### Thanks

Special thanks to all [the contributors](https://github.com/ScreamingHawk/android-slideshow/graphs/contributors) of Slideshow, who have provided images and translations.

I really mean it. You guys rock!
