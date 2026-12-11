# AdShield

An Android ad blocker that filters ads on-device using a local DNS VPN.
No external server is needed: everything runs on your phone.

## How it works

AdShield creates a local VPN using Android's `VpnService`. The VPN never
sends your traffic to another server. It only intercepts DNS lookups,
checks each domain against a blocklist, and blocks the ad domains.

## Status

Work in progress. Currently at the project setup stage.

## Roadmap

- [x] Project setup
- [ ] Start and stop a VPN service with a foreground notification
- [ ] Parse DNS packets and read domain names
- [ ] Blocklist matching and DNS forwarding
- [ ] UI with blocked counter and log
- [ ] Settings, tests and documentation

## Known limitations

DNS-level blocking cannot remove ads served from the same domain as
the content (such as in-stream video or audio ads).

## License

MIT
