# Compilation locale et précautions

Version expérimentale. Le patch ne nécessite ni root ni LSPosed. Ne pas installer sur un téléphone qui contient des titres valides ou qui sert de moyen de transport principal.

1. Installer Python 3, Java et les Android SDK Build Tools depuis les outils officiels Android.
2. Placer les trois fichiers d'origine (base.apk, split_config.arm64_v8a.apk, split_config.xxhdpi.apk) dans un dossier local original/. Les SHA-256 sont vérifiés par patch.py.
3. Depuis la racine du dépôt :

```bash
python3 patch.py original unsigned
keytool -genkeypair -keystore liquid-local.jks -alias liquid -keyalg RSA -keysize 2048 -validity 3650
mkdir -p aligned signed
for f in unsigned/*.apk; do
  name=$(basename "$f")
  zipalign -P 16 -f 4 "$f" "aligned/$name" || exit 1
  apksigner sign --ks liquid-local.jks --ks-key-alias liquid --out "signed/$name" "aligned/$name" || exit 1
  apksigner verify --verbose --print-certs "signed/$name" || exit 1
  zipalign -c -P 16 4 "signed/$name" || exit 1
done
```

Utiliser le même certificat pour tous les splits. Conserver la clé localement et ne jamais la committer. Le package est inchangé ; Android ne permet normalement pas de mettre à jour l'application officielle avec une signature différente. Tester uniquement sur un appareil dédié ou un émulateur compatible, sans l'application officielle installée. Une installation multi-APK standard utilise les trois fichiers signés. Ne pas désactiver les vérifications de signature ou d'intégrité.

La compilation du thème (édition des ressources) et la validation CRC ont été réalisées. La phase d'alignement/signature, les tests Android et la vérification des services restent à faire. La compatibilité des services Google ou des titres n'est pas garantie. Pour revenir à l'application originale, conserver les APK originaux ou utiliser le Play Store ; ne pas effacer de données contenant des titres.

## Checklist avant toute version stable

- [ ] Signature et alignement vérifiés sur les trois APK
- [ ] Installation sur appareil de test
- [ ] Contraste et barre d'état (mode clair/sombre)
- [ ] Carte et recherche d'itinéraires
- [ ] Horaires, arrêts, favoris, accessibilité et trafic
- [ ] Aucun changement de logique des titres ou d'authentification

Pas de redistribution des APK de l'application tierce.
