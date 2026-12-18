# Win Launcher

Launcher per Android con grafica ispirata a **WinUI 3 / Fluent Design**
(Mica, Acrylic, angoli arrotondati, colore d'accento, tipografia pulita) e un
layout pensato per chi ama l'esperienza "desktop" di Windows sul telefono.

Il progetto è un fork di [Lawnchair](https://github.com/LawnchairLauncher/lawnchair)
(branch `16-dev`, basato su Launcher3 di Android 16). Il README originale di
Lawnchair è in [`docs/LAWNCHAIR_README.md`](docs/LAWNCHAIR_README.md).

> Win Launcher è un progetto indipendente: non è affiliato, approvato o
> sponsorizzato da Microsoft né dal team di Lawnchair. "Windows", "WinUI" e
> "Fluent" sono marchi dei rispettivi proprietari e qui sono usati solo per
> descrivere lo stile grafico. Il progetto non contiene codice, icone o risorse
> provenienti da app Microsoft.

## Cosa c'è già

- Tutto Launcher3/Lawnchair: home, dock, drawer, cartelle, widget, gesture,
  ricerca, recenti (QuickSwitch).
- **Tema Fluent**: palette WinUI 3 (accento blu di default, superfici chiare e
  scure in stile Mica), angoli da 4/8 dp, tipografia Fluent (Open Sans al posto
  di Segoe UI, che non è ridistribuibile), dock con sfondo Acrylic.
- **Icone di sistema Fluent UI System Icons** (licenza MIT) nei menu e nelle
  impostazioni.
- **Supporto icon pack** (ereditato da Lawnchair, compatibile con i pack per
  Nova/ADW/Apex): Impostazioni → Generale → Stile icone.

## Compilare

Requisiti: JDK 21 e Android SDK.

```bash
git clone --recurse-submodules https://github.com/danielecamnasio/win-launcher.git
cd win-launcher
./gradlew assembleLawnWithQuickstepGithubDebug
```

L'APK finisce in `build/outputs/apk/lawnWithQuickstepGithub/debug/`.
Ogni push e pull request compila anche l'APK debug con GitHub Actions
(scheda *Actions* → artefatto `win-launcher-debug`).

## Aggiornamenti da Lawnchair

```bash
git remote add upstream https://github.com/LawnchairLauncher/lawnchair.git
git fetch upstream 16-dev
git merge upstream/16-dev
```

## Licenza

Tutto il progetto è distribuito con licenza **Apache 2.0**, la stessa di
Lawnchair e AOSP (vedi [`LICENSE.txt`](LICENSE.txt) e [`NOTICE`](NOTICE)). Il font Open Sans è
distribuito con licenza SIL Open Font License 1.1
(vedi [`licenses/OFL-OpenSans.txt`](licenses/OFL-OpenSans.txt)); le Fluent UI System
Icons con licenza MIT (vedi [`licenses/MIT-FluentUISystemIcons.txt`](licenses/MIT-FluentUISystemIcons.txt)).
