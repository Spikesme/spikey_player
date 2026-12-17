---
name: version-release-push
description: Neue Version von Spikey Player veröffentlichen – versionCode/versionName erhöhen, signiertes Release-APK bauen und prüfen, committen, pushen und GitHub-Release mit APK anlegen, damit der In-App-Updater es findet. Verwenden, wenn der Entwickler "version-release-push" sagt oder eine getestete Version veröffentlichen will.
---

# version-release-push

Veröffentlicht eine getestete Version über GitHub Releases (`Spikesme/spikey_player`), damit installierte Apps
das Update über `update/UpdateChecker` erhalten. Rechnerspezifische Pfade (SDK, build-tools, Keystore) stehen in
`CLAUDE.local.md`.

Wenn der Entwickler diesen Ablauf aufruft, sind **Commit, Push und GitHub-Release ausdrücklich erlaubt**
(Ausnahme von der Regel "nicht committen" in `CLAUDE.md`). Vorher nichts davon ohne seinen Auftrag.

## Ablauf

1. **Stand prüfen**
   - `git status`, `git fetch`, lokaler `main` darf nicht hinter `origin/main` sein.
   - Keine Dateien aus der Local-only-Liste in `CLAUDE.md` (Keystore, `keystore.properties`, `CLAUDE.local.md`,
     `.artifacts/`, `app/release/`, `*.code-workspace`) im Commit.
   - `gh auth status` muss eingeloggt sein.
   - `gh release list -R Spikesme/spikey_player` → letzte veröffentlichte Version.

2. **Version erhöhen** in `app/build.gradle.kts`
   - `versionCode` +1, `versionName` passend erhöhen (z. B. `1.3` → `1.4`, bei kleinen Fixes `1.3.1`).
   - Ist die neue Versionsnummer nicht schon im Auftrag genannt, kurz beim Entwickler nachfragen.
   - Neue Features ggf. in der Feature-Liste von `README.md` ergänzen. Neue Netzwerkfunktion →
     `PRIVACY.md` und `privacy_text` (DE+EN) anpassen.

3. **Bauen und prüfen**
   ```bash
   ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
   - `app/build/outputs/apk/release/app-release.apk` muss existieren (nicht `-unsigned`).
   - `apksigner verify --print-certs <apk>` → Zertifikat-SHA-256 muss
     `6371b187823aea26fcfa81ec3ccbb30a20bb5b5495b76601ed8f94776bc3efcb` sein. Sonst **abbrechen**.
   - `aapt2 dump badging <apk> | head -1` → `versionCode`/`versionName` kontrollieren.
   - Kopieren nach `app/release/spikey-player-<versionName>-release.apk`.

4. **Release-Notes schreiben** (zweisprachig, Deutsch zuerst, dann Englisch; kurze Stichpunkte aus
   Nutzersicht). Werden im Update-Dialog der App angezeigt. Aus `git log <letzter-tag>..HEAD` und dem Diff ableiten.
   Dem Entwickler vor dem Veröffentlichen zeigen, falls er sie nicht schon freigegeben hat.

5. **Commit und Push**
   - Commit-Nachricht auf Deutsch, z. B. `Spikey Player <versionName>: <Kurzbeschreibung>`.
   - `git push origin main`.

6. **GitHub-Release anlegen**
   ```bash
   gh release create v<versionName> app/release/spikey-player-<versionName>-release.apk \
     -R Spikesme/spikey_player --target main --title "Spikey Player <versionName>" \
     --notes-file <notes.md> --latest
   ```
   Kein `--draft`, kein `--prerelease`, sonst sieht der Updater das Release nicht.

7. **Kontrolle**
   ```bash
   curl -s https://api.github.com/repos/Spikesme/spikey_player/releases/latest
   ```
   Muss `tag_name: v<versionName>` und ein Asset mit Endung `.apk` liefern.

8. **Abschluss**: Release-Link nennen und deutsche Checkliste für das Gerät ausgeben, z. B.
   - Einstellungen → "Jetzt nach Updates suchen" → Version wird angeboten?
   - Aktualisieren → Download, Installation, App startet mit neuer Version, Daten (Playlists, Favoriten) erhalten?
