# Kagescan IP Scan

A fast, lightweight, cross-platform desktop **IP, Port & Network Topology Scanner** built with **Java 21** and **Eclipse SWT**, featuring a clean monochrome black/white/gray desktop interface and an interactive **Modem / Router & Devices** network map.

> **Authorized Use Only**: Scan only networks, IP ranges, and devices that you own or have explicit authorization to test.

---

## Features

- **Minimalist Monochrome Desktop UI (SWT)**
  - Clean black, white & gray visual design with custom anti-aliased rounded badges, modern action buttons, and a virtual results table (`SWT.VIRTUAL`) that stays responsive even on large subnet scans.
  - Classic fast scanning workflow: Start/End IP inputs, Range / CIDR / Single IP selector, Hostname/CIDR resolver, automatic local network detection, Start/Stop, and Pause/Resume.
  - Sortable (numeric IP, numeric Ping ms, port count, lexical), resizable, drag-and-drop reorderable, and toggleable columns.
  - Live filter dropdown (`All Hosts`, `Alive Only`, `With Open Ports`, `Dead Only`) and real-time search across IP, hostname, MAC, vendor, and ports.
  - Right-click context menu: Show Details, Copy IP/Hostname/MAC/All, Open in Browser (HTTP/HTTPS), Scan Selected Host, Scan Selected Host's Ports, Export Selected.
  - Multi-language support (**English** & **Italiano**) and selectable themes (`Classic Light`, `Dark`, `System Default`).

- **Interactive Network Topology Map (`Ctrl+M`)**
  - Automatically detects the active **Modem / Router** (OS default gateway) and renders a visual diagram connecting it to every discovered live device on the network.
  - Displays live ping latency badges on links, device-type icons (Modem, This PC, Server/PC, Mobile, IoT), open port badges, pan/zoom, double-click host details, right-click actions, and **PNG image export**.

- **IPv4 & IPv6 Scanning**
  - Single IP, custom `Start - End` ranges, and CIDR notation (e.g. `192.168.1.0/24`, `fe80::/120`).
  - Automatic detection of the running user's local network interface and subnet on startup (no hardcoded personal IPs).
  - Lazy streaming IP iteration for low memory consumption.

- **Real Host Detection & Modular Fetchers**
  - ICMP reachability (`InetAddress.isReachable` and native OS `ping` with TTL & OS inference) plus TCP fallback detection (`SYN/ACK` and `RST`) when ICMP is blocked.
  - Reverse DNS hostname lookup & forward DNS verification (`FCrDNS`).
  - Cross-platform OS ARP cache MAC detection (Windows, Linux, macOS) + local NIC MAC lookup.
  - Built-in IEEE OUI MAC vendor database (`oui.txt`) with optional user override at `~/.kagescan-ip-scan/oui.txt`.
  - Pure-Java NetBIOS Node Status (`NBSTAT`, UDP port 137) query for computer name, workgroup/domain, and MAC.
  - Modular `Fetcher` interface and `FetcherRegistry` for adding custom columns/fetchers.

- **Dedicated Port Selection & Async TCP Port Scanner**
  - Preconfigured default ports: `21-22,23,25,80,443,445,3389,5800,5900`.
  - Supports individual ports, comma-separated lists, ranges, mixed lists, automatic deduplication, `1-65535` validation, saved custom port presets, and large-range warnings.
  - Asynchronous TCP socket scanning distinguishing `OPEN`, `CLOSED`, and `FILTERED` ports.

- **Export & Session Persistence**
  - Export all, filtered, or selected results to **CSV** (custom delimiter & headers) or aligned **TXT**.
  - Save and reopen complete scan sessions (`*.kagescan.json`).
  - User preferences are stored locally per user in `~/.kagescan-ip-scan/settings.json` (never inside the repository).

---

## Requirements

- **Java 21+** (JDK 21 required for building and native packaging)
- **Windows 10 / 11** (x64 / arm64), **Linux** (GTK x64 / arm64), or **macOS** (Cocoa x64 / arm64)
- Gradle Wrapper (`gradlew.bat` / `gradlew`) is included — no global Gradle installation required.

---

## Quick Start

### Run directly with Gradle
Windows (PowerShell / CMD):
```powershell
.\gradlew.bat run
```
Linux / macOS:
```bash
./gradlew run
```

### Run Automated Tests
```powershell
.\gradlew.bat test
```

### Build Runnable Fat JAR
```powershell
.\gradlew.bat fatJar
java -jar build/libs/kagescan-ip-scan-1.0.0-win32.win32.x86_64.jar
```

### Package Native Windows Executable (`.exe`)
```powershell
.\gradlew.bat packageWindowsApp
```
Creates a self-contained Windows desktop bundle with bundled Java runtime and custom icon at:
```text
build/dist/KagescanIPScan/KagescanIPScan.exe
```

---

## Project Architecture

```text
src/main/java/com/pulseip/
├── PulseIpScannerApp.java      # Application entry point
├── range/                      # IPv4/IPv6 addresses, CIDR parser, validation & streaming ranges
├── net/                        # Local NIC & gateway detection, ArpCache, NetBiosClient, OuiDatabase
├── detection/                  # HostDetector (ICMP, Native OS Ping + TTL, TCP fallback)
├── ports/                      # PortSpec parser/validator & async TcpPortScanner
├── fetchers/                   # Modular Fetcher interface, registry & 9 built-in fetchers
├── engine/                     # Multithreaded ScanEngine (pause/resume/stop, backpressure, progress)
├── results/                    # ResultsStore, HostResult, filtering & typed sorting
├── export/                     # ExportManager (CSV, TXT, JSON session save/reopen)
├── settings/                   # AppSettings, SettingsManager, PortPreset & I18n (EN/IT)
└── ui/                         # SWT Desktop UI (MainWindow, NetworkMapDialog, PreferencesDialog,
                                # PortSelectionDialog, FetchersDialog, HostDetailsDialog,
                                # PillBadge, ModernButton, AppIcons, ThemeManager)
```

---

## Extending

- **Custom Fetchers**: Implement `com.pulseip.fetchers.Fetcher` and register it with `FetcherRegistry`.
- **Extended OUI Database**: Place a standard IEEE `oui.txt` file at `~/.kagescan-ip-scan/oui.txt` and Kagescan IP Scan will merge it automatically on launch.

---

## License

Released under the [MIT License](LICENSE).
