# EasyPOS 360 V0.8 — JdeL SARL

Projet Android natif Java, minSdk 23 (Android 6), compile/target 35, JDK 17, AGP 8.7.3, Gradle 8.9. Le nom technique historique `com.acg.easypos360` est conservé pour la continuité d'installation ; l'identité visible est JdeL SARL. Ce ZIP contient les sources, pas une APK compilée.

## Compiler avec GitHub Actions
1. Créer un dépôt privé EasyPOS360-Android sur GitHub. Décompresser le ZIP Android dédié ; placer **le contenu** à la racine du dépôt (`app/`, `build.gradle`, `settings.gradle`, `.github/`, `checks/`). Ne pas oublier les dossiers commençant par un point. Ne pas publier la base, le projet PHP ou des mots de passe.
2. Depuis le dossier décompressé, PowerShell :
   ```powershell
   git init
   git add .
   git commit -m "EasyPOS 360 V0.8"
   git branch -M main
   git remote add origin https://github.com/VOTRE-COMPTE/EasyPOS360-Android.git
   git push -u origin main
   ```
3. Dans GitHub > Actions > EasyPOS 360 - Generer APK Android, lancer Run workflow si nécessaire. Dans le résultat réussi > Artifacts, télécharger EasyPOS360-V0.8-APK, extraire EasyPOS360-V0.8-debug.apk et installer sur Android. Une APK debug est destinée aux essais : les clés debug des runners peuvent changer entre compilations. Pour distribuer des mises à jour sans désinstallation, générer une APK release signée par une clé JdeL stable, sauvegardée hors dépôt. Ne pas désinstaller une application activée sans prévoir un nouveau code.

## Compiler localement (facultatif)
Ouvrir ce dossier dans Android Studio, choisir JDK 17, installer SDK API 35 et Gradle 8.9 si nécessaire. Utiliser Gradle assembleDebug (Gradle 8.9 installé) ; le projet ne contient pas de wrapper binaire. APK : app/build/outputs/apk/debug/app-debug.apk.

## Connecter au XAMPP
Mettre à jour app/ et public/ du serveur avec V0.8, conserver config.php et la base. Aucun SQL nouveau. Démarrer Apache/MySQL. Sur le PC, `ipconfig`, relever IPv4 privée de l'adaptateur Wi-Fi. Depuis le téléphone sur le même réseau, tester dans Chrome `http://IP_DU_PC/EasyPOS360/public/` (exemple 192.168.1.10). Si inaccessible, vérifier pare-feu Windows : autoriser Apache uniquement sur réseau privé et vérifier isolation Wi-Fi. Ne pas ouvrir phpMyAdmin/MySQL sur Internet. Dans APK > Serveur, saisir cette même URL. Le localhost du téléphone n'est pas le PC. En production utiliser HTTPS avec certificat valide, pas HTTP, ni tunnel de démonstration non maîtrisé.

## Licence
L'APK est une WebView indépendante du navigateur PC ; elle a ses propres cookies. Dans Super ROOT > Terminaux POS, augmenter la limite si nécessaire, ou révoquer uniquement un appareil de test non utilisé. Générer un code pour le smartphone, ouvrir Licence & terminal dans APK, activer. Le code est unique. Changer de domaine, effacer les données ou désinstaller peut exiger une nouvelle activation. Les cookies sont conservés pour un simple rechargement ou une reconfiguration sur la même origine.

## Imprimer
Associer l'imprimante dans les réglages Bluetooth Android. Dans APK > Test BT, choisir 58 ou 80 mm, accorder l'autorisation Appareils à proximité si demandée, choisir l'imprimante associée. Seul Bluetooth classique SPP/RFCOMM compatible ESC/POS est pris en charge. Test BT ne crée aucune vente. Ouvrir une vente existante ou en créer une après ouverture de caisse ; cliquer Imprimer 58 mm ou 80 mm dans la page du ticket (ou Ticket dans la barre Android), puis sélectionner l'imprimante. Vérifier le papier. Un envoi réussi ne garantit pas l'impression physique. Une réimpression n'ajoute ni vente ni mouvement de caisse. Les imprimantes intégrées propriétaires (SUNMI, iMin, etc.), BLE seul, USB et réseau ne sont pas supportées par cette version ; identifier le modèle exact pour son SDK. 32/48 colonnes sont des valeurs usuelles à vérifier selon le modèle. Les accents sont translittérés ; pas de QR, coupe automatique ni certification fiscale.

## Limites
Application en ligne uniquement ; pas de vente hors connexion. HTTPS exigé en production, HTTP IP privée réservé aux essais. Le contrôle de licence est lié à la WebView (cookie), non au numéro de série matériel. Pas de compilation Android ni de test sur imprimante physique réalisé ici. Test Java autonome de formatage : `bash checks/test-ticket.sh`.
