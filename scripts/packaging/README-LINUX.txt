OfflineOTP for Linux
====================

The portable app image keeps its files inside the OfflineOTP folder. Its program
icon is available immediately as ./offlineotp.png.

To show the icon on a desktop launcher and add OfflineOTP to the applications
menu, run this command from the extracted OfflineOTP folder:

    ./install-desktop-entry.sh

No root access is required. The installer writes:

    ./OfflineOTP.desktop
    ${XDG_DATA_HOME:-~/.local/share}/applications/OfflineOTP.desktop
    ${XDG_DATA_HOME:-~/.local/share}/icons/hicolor/256x256/apps/offlineotp.png

Re-run the installer after moving or renaming the OfflineOTP folder so its
absolute launcher path is updated. To start the app without installing a
launcher, run ./bin/OfflineOTP.
