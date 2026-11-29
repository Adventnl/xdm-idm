# Internet Download Manager

Download, pause, and resume files on Windows 11.

[Download the Windows 11 installer](https://github.com/Adventnl/xdm-idm/releases/latest). Open the `.exe` and follow the setup wizard. Java is included.

## Chrome and Edge developer extension

1. Run `browser-extension/package-chrome.sh --developer` from this checkout. It creates an unpacked extension in `browser-extension/build/xdm-chrome-developer` and a ZIP beside it.
2. Open `chrome://extensions` or `edge://extensions`, enable **Developer mode**, and choose **Load unpacked**. Select the generated folder, or extract the ZIP and select the folder containing `manifest.json`.
3. Start the desktop app built from this checkout. Right-click a file link or a YouTube video page and select **Download with XDM-IDM**. If YouTube opens its own menu, right-click beside the player.
4. For YouTube, choose **Install missing** if prompted for yt-dlp and Deno. If installation fails, use **Browse** to select local copies. Choose **Get formats**, pick a format, and select **Download**.

To build and run the desktop app with Maven, point the [sample toolchain](packaging/toolchains.sample.xml) at JDK 25 and save it as `~/.m2/toolchains.xml`.

```sh
mvn -pl xdm-app -am package
java -jar xdm-app/target/xdm-app.jar
```

For a macOS app bundle, use `packaging/fetch-jdk.sh` to get the pinned JDK, then run `packaging/build-bundle.sh` with that JDK on your path.

[License](LICENSE)
