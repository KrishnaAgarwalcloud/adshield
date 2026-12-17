# AdShield

An Android ad and tracker blocker that runs entirely on your phone. It uses a
local VPN that never leaves the device, so no external server ever sees your traffic.

<img src="docs/screenshot.png" alt="AdShield screenshot" width="300">

## How it works

AdShield creates a local VPN with Android's `VpnService`, but only routes DNS
traffic through it (a fake DNS server address, `10.0.0.1`). Everything else
goes straight to the internet.

1. An app asks "what is the address of `ads.example.com`?"
2. AdShield reads the raw packet, parses the DNS question, and extracts the domain.
3. If the domain (or any parent domain) is on the blocklist, AdShield replies
   "this domain does not exist" (NXDOMAIN), so the ad never loads.
4. Otherwise it forwards the question to a real DNS server (`1.1.1.1`) and hands
   the answer back to the app.

Packets are read on a background thread, and lookups are forwarded by a small
worker pool so one slow lookup never holds up the others.

## Features

- Blocks ad, tracker and telemetry domains system-wide, in every app and browser
- Runs on-device: no account, no server, no data leaves your phone
- Supports several blocklist formats (hosts files, dnsmasq `local=/domain/`, AdBlock `||domain^`, plain domains)
- Custom rules in `blocklist_custom.txt`
- Live counter and list of recently blocked domains
- Foreground notification so Android keeps the VPN alive in the background

## Tech

Kotlin, Jetpack Compose, Android `VpnService`, raw IPv4/UDP/DNS packet handling.

## Setup

1. Clone the repo and open it in Android Studio.
2. (Recommended) Download the HaGeZi Pro list into the assets folder:

   ```powershell
   Invoke-WebRequest -Uri "https://raw.githubusercontent.com/hagezi/dns-blocklists/refs/heads/main/dnsmasq/pro.txt" -OutFile "app\src\main\assets\blocklist_pro.txt"
   ```

3. Connect an Android phone with USB debugging on and press **Run**.
4. Tap **Start** and approve the VPN connection request.

For best results, turn off **Private DNS** in Android settings and
**Use secure DNS** in Chrome, because encrypted DNS bypasses the VPN.

## Known limitations

- DNS blocking cannot remove ads served from the same domain as the content
  (for example in-stream video or audio ads).
- Apps that use their own encrypted DNS (DNS over HTTPS) bypass AdShield.
- Ad networks that rotate throwaway domains can slip past any list until it is updated.
- IPv4 only for now.

## Roadmap

- [x] Project setup
- [x] Foreground VPN service with start/stop
- [x] DNS parsing, blocklist matching and forwarding
- [x] On-screen counter and recent blocks
- [x] Unit tests
- [ ] Whitelist and per-app settings
- [ ] Choice of upstream DNS server
- [ ] Start on boot

## Credits

- Blocklists: [StevenBlack/hosts](https://github.com/StevenBlack/hosts) (MIT) and
  [HaGeZi DNS Blocklists](https://github.com/hagezi/dns-blocklists)

## License
MIT, see [LICENSE](LICENSE)
## Contributors

- Krishna Agarwal
