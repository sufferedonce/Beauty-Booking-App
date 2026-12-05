# 💄 BeautyBook

**Android app for booking beauty-salon appointments, with separate client and admin roles, OTP login and an analytics dashboard.**

![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/language-Java-ED8B00?logo=openjdk&logoColor=white)
![Database](https://img.shields.io/badge/database-SQLite-003B57?logo=sqlite&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)

BeautyBook was built as a diploma project. It covers the full booking flow: a client picks a service, a master and a time slot, and the salon administrator manages bookings and tracks business statistics.

## Screenshots

<!-- Replace with real screenshots: put images in /docs/screenshots -->
| Login (OTP) | Service selection | Booking | Admin dashboard |
|:---:|:---:|:---:|:---:|
| ![](docs/screenshots/login.png) | ![](docs/screenshots/services.png) | ![](docs/screenshots/booking.png) | ![](docs/screenshots/dashboard.png) |

## Features

### For clients
- Sign-in with a one-time password (OTP)
- Browse services and masters
- Book an appointment by choosing a date and time slot
- View, and cancel upcoming bookings

### For administrators
- Separate admin role with its own interface
- Manage services, masters and bookings
- Analytics dashboard: booking statistics and key business metrics

## Tech stack

| Area | Technology |
|---|---|
| Platform | Android |
| Language | Java |
| Local storage | SQLite |
| Auth | OTP-based flow |
| IDE | Android Studio |

## Getting started

### Requirements
- Android Studio (latest stable version)
- Android SDK (set `minSdk` / `targetSdk` as in `app/build.gradle`)
- An emulator or a physical Android device

### Run

```bash
git clone https://github.com/<your-username>/BeautyBook.git
cd BeautyBook
```

1. Open the project in Android Studio.
2. Wait for the Gradle sync to finish.
3. Select an emulator or a connected device.
4. Press **Run ▶**.

### Test accounts

<!-- Fill in with your demo credentials, or remove this section -->
| Role | Login | Password / OTP |
|---|---|---|
| Client | `...` | `...` |
| Admin | `...` | `...` |

> OTP codes are generated locally for demonstration purposes; no real SMS gateway is connected.

## Project structure

<!-- Adjust to match the real package layout -->
```
app/src/main/java/.../beautybook/
├── activities/     # screens (client and admin)
├── adapters/       # RecyclerView adapters
├── database/       # SQLite helper and DAO-style classes
├── models/         # data classes (User, Service, Booking, ...)
└── utils/          # helpers (OTP, validation, date formatting)
```

## Roadmap

- [ ] Migrate the data layer from raw SQLite to Room
- [ ] Rewrite or extend the codebase in Kotlin
- [ ] Remote backend and push notifications
- [ ] Unit and UI tests

## Author

**Zack** — Shymkent, Kazakhstan
GitHub: [@your-username](https://github.com/your-username)

## License

Distributed under the MIT License. See [LICENSE](LICENSE) for details.
