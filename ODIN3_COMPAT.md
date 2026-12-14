# Compatibilité Odin 3 : xemu (Xbox)

Notre propre liste de compatibilité, tenue d'après nos tests sur l'AYN Odin 3 (Snapdragon 8 Elite, Adreno 830) avec notre build de la branche `odin3`. Chaque test met à jour la ligne du jeu : statut, mesure, date et commit testé.

Autres émulateurs : [Eden (Switch)](https://github.com/HamzaDevz/eden/blob/odin3/ODIN3_COMPAT.md) · [Azahar (3DS)](https://github.com/HamzaDevz/azahar/blob/odin3/ODIN3_COMPAT.md) · [Dolphin (GC/Wii)](https://github.com/HamzaDevz/dolphin/blob/odin3/ODIN3_COMPAT.md) · [Cemu (Wii U)](https://github.com/HamzaDevz/Cemu/blob/odin3/ODIN3_COMPAT.md) · [Vita3K (Vita)](https://github.com/HamzaDevz/Vita3K/blob/odin3/ODIN3_COMPAT.md) · [aPS3e (PS3)](https://github.com/HamzaDevz/aps3e/blob/odin3/ODIN3_COMPAT.md) · [Bachata S4 (PS4)](https://github.com/HamzaDevz/bachata-s4/blob/odin3/ODIN3_COMPAT.md) · [xemu (Xbox)](https://github.com/HamzaDevz/xemu/blob/odin3/ODIN3_COMPAT.md)

## Échelle

| Statut | Sens |
|---|---|
| 🟢 Parfait | vu en partie, plein régime, aucun défaut vu |
| 🔵 Jouable | vu en partie, défauts mineurs |
| 🟡 Problèmes | vu en partie, défauts gênants (fps, graphismes, son) |
| 🟠 Menus/intro | démarre, pas encore vu en partie |
| 🔴 Ne marche pas | crash, écran noir ou blocage |
| ⚪ Non testé | présent sur la console, jamais lancé |

## Comment on teste

Paquet `com.izzy2lost.x1box.odin3` (X1 BOX, port Android de xemu), comparé à `com.izzy2lost.x1box.master` pour l'amont. Banc adb dans `tools/odin3/` : `run.sh` lance le disque et joue le scénario `survey.txt` (boot 20 s, intro 40 s sans toucher, Start/A dans les menus, puis ~44 s de jeu avec A toutes les 10 s) ; `poll.sh` relève la puissance et les températures ; une capture par phase. Console refroidie avant chaque run (GPU < 40 °C). Réglages par défaut (Vulkan), `install.sh` force le 60 Hz dans l'EEPROM pour les disques PAL. « fps » = images réellement affichées.

Depuis le 13/12, chaque disque a son réglage par jeu (`tools/odin3/pergame.sh`, clé = nom du fichier, appliqué aussi aux lancements ES-DE) : le cœur qui tient le mieux le jeu et la résolution ×5 (2400p, au-delà de l'UHD). hakuX tient ×5 sur tous les jeux qu'il fait tourner (Hulk : même fps en ×4) ; xemu reste pour XIII (écran noir sur hakuX) et Ninja Gaiden, ce dernier en ×3 (1440p), seule résolution qui tient presque 60 en jeu. Toutes les mesures ×5 avec le pilote GPU du système. « Saut d'image » = `flicker.py` sur 12 s filmées en fin de run.

## Jeux

| Jeu | Statut | Vu jusqu'à | Mesure | Notes | Testé le | Build |
|---|---|---|---|---|---|---|
| Burnout 3 Takedown (EU) | 🔵 Jouable | en course en ×5 : Tour du monde, Downtown (USA), Road Rage 1, accélérateur tenu 43 s (13/12) ; Silver Lake Southbound en ×2 (12/12) | hakuX ×5 en Road Rage : 56,4 fps, 6,5 % d'images lentes, creux 32 aux takedowns, GPU 53 % à 660 MHz ; ×4 : 57,2 fps, 5,1 % ; ×2 : 55,1 fps, 8,9 % (creux 42) : limité par le processeur, pas par la résolution, donc ×5 gardé ; sauts d'image 0,58/s en ×5 (3,76/s en ×4), vérifiés image par image : étincelles et explosions des takedowns, aucun défaut ; intro et menus en ×5 60,0 fps ; en ×2 en course, lancé par ES-DE : 60,0 fps (59,4-60,1) sur 3 courses, 0,13 à 0,47 saut d'image/s (les coupes de caméra du crash). Cœur xemu : 5,27/s après la fusion amont, 5,28/s sur l'APK master | Le clignotement venait du rendu Vulkan de xemu (route remplacée par la texture d'un autre lieu, grille verte, texte EA Trax brouillé une image sur deux), aussi sur l'amont ; aucun réglage de xemu ne le corrige. Réglé par jeu : cœur hakuX + ×5 (2400p, ×2 le 12/12) ; hakuX reprend la langue et le 60 Hz de l'EEPROM xemu ; image 4:3. Home ou Select+Start ramène à ES-DE ; en ×3 et une fois en ×2 la voiture n'a pas démarré (mesures écartées) | 2026-12-13 | 4e3fb3992e |
| Crazy Taxi 3 (EU) | 🟢 Parfait | en jeu, une course puis les résultats | hakuX ×5 : intro 59,4 fps, jeu 59,9 fps, aucun saut d'image (0/s) | réglé par jeu hakuX ×5 ; xemu ×2 : intro 55,8 fps (creux 45), jeu 58,6 | 2026-12-13 | f39eeb456e |
| 007 Everything or Nothing (EU) | 🟢 Parfait | en jeu, tutoriel « Combat élémentaire 1 », menu pause | hakuX ×5 : 30,0 fps réguliers en jeu (cadence du jeu), intro 27,8 | réglé par jeu hakuX ×5 ; xemu perd le focus (plantage) au bout de ~10 s, en ×2 comme en ×5 | 2026-12-13 | f39eeb456e |
| Capcom Classics Collection Vol. 1 (USA, EU) | 🟠 Menus/intro | démo de Ghosts'n Goblins, commandes de 1943 | hakuX ×5 : 60,0 fps dans les menus, intro 50,8 | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Capcom Classics Collection Vol. 2 (USA) | 🟢 Parfait | en jeu (Captain Commando) | hakuX ×5 : 60,0 fps en jeu, intro 32,0 (vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Castlevania Curse of Darkness (EU) | 🟠 Menus/intro | saisie du nom | hakuX ×5 : 60,0 fps, intro 33,9 (vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Riddick Butcher Bay (EU) | 🟠 Menus/intro | saisie du nom | hakuX ×5 : 60,0 fps, intro 57,5 | réglé par jeu hakuX ×5 ; xemu ×1 : 59,9 fps (28/10) | 2026-12-13 | f39eeb456e |
| Conker: Live & Reloaded (EU) | 🟠 Menus/intro | logo Rare, menu des profils | hakuX ×5 : 30,0 fps réguliers au menu (cadence du jeu), intro 60,0 ; xemu ×5 : 29,9 | réglé par jeu hakuX ×5, aussi pour l'image `.xiso.iso` | 2026-12-13 | f39eeb456e |
| FIFA Street 2 (EU) | 🟠 Menus/intro | écran titre | hakuX ×5 : 60,0 fps, intro 60,0 | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Fable (EU) | 🟠 Menus/intro | création du profil | hakuX ×5 : 60,0 fps au menu, intro 30,0 (cadence de la vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Harry Potter Quidditch World Cup (EU) | 🟠 Menus/intro | écran titre | hakuX ×5 : 60,0 fps, intro 25,5 (vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Headhunter Redemption (USA, EU) | 🟠 Menus/intro | cinématique d'ouverture | hakuX ×5 : 30,0 fps réguliers (cadence du jeu) ; xemu ×5 : pareil | 0,83 saut d'image/s = flash d'appareil photo et coupes de la cinématique (vérifié image par image), pareil sur xemu ; réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Hulk (USA) | 🔵 Jouable | en jeu, premier niveau | hakuX ×5 : 57,4 fps en jeu (creux 49) ; ×4 : 57,6, donc limité par le CPU et non par la résolution ; xemu ×5 : 50,0 | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Tomb Raider Legend (USA, EU) | 🟠 Menus/intro | cinématique d'ouverture | hakuX ×5 : 60,0 fps | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Legend of Spyro: A New Beginning | 🟠 Menus/intro | cinématique d'ouverture | hakuX ×5 : 30,0 fps réguliers ; xemu ×5 : 27,5 | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Mafia (FR) | 🟠 Menus/intro | création du profil | hakuX ×5 : 60,0 fps | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Max Payne (EU) | 🟢 Parfait | en jeu, menu pause | hakuX ×5 : 60,0 fps, intro 37,9 (vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Metal Slug 3 (EU) | 🟢 Parfait | mission 1 | hakuX ×5 : 60,0 fps, décor complet | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Metal Slug 4 (USA, EU) | 🟢 Parfait | mission 1 | hakuX ×5 : 60,0 fps, décor complet | le décor noir de xemu n'existe pas sur hakuX ; réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Metal Slug 5 (USA) | 🟢 Parfait | mission 1 jusqu'au game over | hakuX ×5 : 60,0 fps, décor complet | les tuiles noires de xemu n'existent pas sur hakuX ; réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Midnight Club 3 DUB Edition (EU) | 🟠 Menus/intro | cinématique du garage | hakuX ×5 : 29,9 fps réguliers ; xemu ×5 : 27,2 (creux 24) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| MotoGP (EU) | 🟢 Parfait | en course | hakuX ×5 : 60,0 fps (xemu ×1 : 56,2 le 18/10, limité par le CPU) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| MotoGP 2 (EU) | 🟠 Menus/intro | menu solo | hakuX ×5 : 60,0 fps, intro 59,3 | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Ninja Gaiden (EU) | 🔵 Jouable | nouvelle partie (Normal) jusqu'au chapitre 1, Ryu qui court et frappe vers la cascade, 30 s mesurées (13/12) | xemu en jeu : ×3 58,8 fps, 3,0 % d'images lentes, creux 58, processeur à 98 °C ; ×4 56,1 fps, 9,6 % ; ×5 53,8 fps, 6,3 %, processeur à 103 °C ; aucun saut d'image en ×3 et ×4, en ×5 0,58/s quand la caméra passe dans la paroi rocheuse (moitié d'écran noire 3 images, même endroit vu en ×3) ; cinématique d'ouverture en ×5 59,7 fps, hakuX ×5 30,0 ; ×1 en jeu 58,3 fps (19/10) | réglé par jeu xemu ×3 (1440p), aussi pour l'image `.xiso.iso` : ×4 et ×5 tiennent moins bien, la limite vient surtout du processeur (TCG 76 %) ; le scénario `ng-newgame` écrit sur le disque dur, remis en l'état après chaque essai | 2026-12-13 | d088a1e218 |
| Ninja Gaiden Black (EU) | 🟠 Menus/intro | intro (combat contre le démon) | hakuX ×5 : 60,0 fps, 1,1 % d'images lentes | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Pro Evolution Soccer 5 (EU) | 🟠 Menus/intro | chargement des options | hakuX ×5 : 60,0 fps, intro 25,5 (vidéo) | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Sonic Heroes (EU) | 🟠 Menus/intro | démo du premier niveau | hakuX ×5 : 59,4 fps | bloqué au démarrage sur xemu (28/10), démarre sur hakuX ; réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Soulcalibur II (EU) | 🟠 Menus/intro | intro, dialogue de sauvegarde | hakuX ×5 : 60,0 fps | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Street Fighter Anniversary Collection (JP, EU) | 🟠 Menus/intro | écran titre (démo) | hakuX ×5 : 60,0 fps | 1,84 saut d'image/s = montage rapide de l'écran titre (vérifié image par image) ; réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| Top Spin (EU) | 🟠 Menus/intro | choix de la manette | hakuX ×5 : 60,0 fps | réglé par jeu hakuX ×5 | 2026-12-13 | f39eeb456e |
| XIII (USA, EU) | 🔵 Jouable | partie multiconsole en ligne (relais xemu de-1) dans les deux sens contre un xemu Mac et contre le PC 5080 sous Windows installé par tools/odin3/XIII-en-ligne.exe (xemu 0.8.140 + correctif nvnet, release xemu-win-systemlink) : Odin hôte (Mac 2 min 50, PC 2 min 33) et Odin invité (Mac 2 min 30, PC manche entière de 5 min), les deux joueurs au tableau des scores, y compris quand l'un cherche déjà la partie pendant que l'autre charge ; installation neuve des deux côtés (exe dans un dossier vierge du PC, copie neuve de X1 BOX sur Android : un seul dossier choisi, disque vierge téléchargé, XIII en ligne sans aucun réglage) : l'Android voit et rejoint la partie du PC, les deux au tableau des scores à 3 min 40 ; en un clic (installation neuve, MCPX, BIOS et image de XIII posés en vrac dans Téléchargements) : Android ne demande que l'accès à tous les fichiers, puis trouve tout seul, télécharge le disque vierge et démarre XIII relié au relais en 19 s, l'icône y retourne ensuite directement ; Windows : double-clic sur l'exe, XIII plein écran en 8 s ; les deux arrivent au menu de XIII avec un profil neuf | xemu ×5 : 59,9 fps | réglé par jeu xemu ×5 + relais de-1.lan.xemu.app:9938 ; depuis d088a1e218 la partie tient dans les deux sens (avant : invité éjecté ~25 s après, « Cette session n'existe plus », la carte réseau émulée restait sourde dès que sa file se remplissait) ; chargement d'une partie ~35 s en hôte, ~50 s en invité ; pas de bots en multiconsole ; hakuX : écran noir ; le xemu Windows officiel a le même défaut : un PC hôte qui charge pendant que l'Odin cherche reste sourd et l'Odin ne voit jamais sa partie (vu le 2026-12-14), d'où le xemu Windows corrigé que télécharge l'installeur ; un profil XIII créé juste avant que xemu soit tué de force n'est pas gardé | 2026-12-14 | b0e8432c60 + ce commit (X1 BOX en un clic) |
| Psychonauts (EU) | 🟠 Menus/intro | écran titre | hakuX ×5 : 25,0 fps réguliers (version PAL 50 Hz, la moitié) ; xemu ×5 : 8,3 fps, xemu ×3 : 19,0 | réglé par jeu hakuX ×5 ; xemu ×1 donnait 29,9 fps à l'intro (28/10) | 2026-12-13 | f39eeb456e |

La série s3 a tourné sur un build local repris tel quel dans 6a72f0528e ; seul MotoGP a été remesuré sur l'APK exacte.
