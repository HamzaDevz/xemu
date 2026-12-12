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

## Jeux

| Jeu | Statut | Vu jusqu'à | Mesure | Notes | Testé le | Build |
|---|---|---|---|---|---|---|
| Burnout 3 Takedown (EU) | 🔵 Jouable | en course, Silver Lake Southbound (USA), 5 rivaux, accélérateur tenu 18 s puis 15 s filmées | cœur hakuX en HD ×2 et 60 Hz, lancé par ES-DE : 60,0 fps (59,4-60,1) sur 3 courses, une fenêtre de 5 s à 41,3 fps au 1er run seulement ; image : 0,47, 0,20 et 0,13 saut d'image anormal par seconde (les coupes de caméra du crash). Avant, cœur xemu : 3,74/s sur l'ancien build (c3d2af05da), 5,27/s après la fusion amont, 5,28/s sur l'APK master | Le clignotement venait du rendu Vulkan de xemu (route remplacée par la texture d'un autre lieu, grille verte, texte EA Trax brouillé une image sur deux), aussi sur l'amont ; cache de textures agrandi, mémo de plages coupé et compilation synchrone n'y changent rien (4,81/s), cache de descriptor sets coupé = crash vkUpdateDescriptorSets. Réglé par jeu : cœur hakuX + HD ×2 (x1box_per_game_settings, clé = nom du fichier) ; hakuX reprend la langue et le 60 Hz de l'EEPROM xemu ; image 4:3. Home ou Select+Start ramène à ES-DE ; les autres jeux restent sur xemu (Crazy Taxi 3 vérifié) | 2026-12-12 | c56ed1baa3 |
| Crazy Taxi 3 (EU) | 🔵 Jouable | en jeu, ligne de départ | 59,1 fps en jeu, 7,8 W, CPU 92 °C (18/10) ; intro 54,9 fps, 5 images au-delà de 34 ms en 32 s (53,3 fps et 36 sans la compilation asynchrone) | intro vidéo saccadée ; jamais vu en pleine course | 2026-10-28 | 619c031ac4 |
| MotoGP (EU) | 🔵 Jouable | en course, tour 1 (moto à l'arrêt) | 56,2 fps en course, 6,3 % d'images lentes, 8,9 W, CPU 104 °C | limité par le CPU, n'atteint pas 60 ; x87 et cache (4baf65b0ac, 6a72f0528e) : course 52 → 56,5 fps | 2026-10-18 | 6a72f0528e |
| Metal Slug 3 (EU) | 🔵 Jouable | début de la mission 1 | 59,7 fps, 0,08 % d'images lentes, 6,3 W, CPU 64,8 °C, GPU 45,1 °C | décor et quatre portraits complets ; 6c13ef471b propage l'invalidation à toutes les textures partageant une page VRAM | 2026-10-19 | 6c13ef471b |
| Metal Slug 4 (USA, EU) | 🟡 Problèmes | en jeu | 59,1 fps, 6,1 W, CPU 70 °C | la majeure partie du décor est noire (même bug que MS3) | 2026-10-18 | 4e2b2f34c9 |
| Metal Slug 5 (USA) | 🟡 Problèmes | en jeu | 57,5 fps, 6,7 W, CPU 90 °C | tuiles noires ; seul jeu où l'amont fait mieux (59,1 fps, mais 11,9 W) | 2026-10-18 | 6a72f0528e (série s3) |
| Ninja Gaiden (EU) | 🔵 Jouable | début du chapitre 1, vallée et cascade ; déplacements, sauts et attaques | 58,3 fps sur 19,8 s, 4,9 % d’images lentes, pire 83,3 ms | enfin mesuré en jeu (`codex-ng-real/gameplay`) ; cible native 60, pas encore un 60 stable ; image correcte sur le passage, suite non testée | 2026-10-19 | 6a72f0528e |
| Conker: Live & Reloaded (EU) | 🟠 Menus/intro | logo Rare, menu profil | intro 59,8 fps, menu 29,9 fps, 2,9 W (18/10) ; scène d'attraction 26,4 fps (cible 30), 437 images au-delà de 34 ms en 32 s | l'image `.xiso.iso` affichait « disque endommagé », le `.iso` du 18/10 non ; le 28/10 la limite vient d'environ 20 relectures GPU vers RAM de surfaces par image (Surf 11,8 ms + Fin 12,3 ms sur 44 ms), la compilation asynchrone n'y change rien | 2026-10-28 | 619c031ac4 |
| Soulcalibur II (EU) | 🟠 Menus/intro | intro (720p), sauvegarde | 59,9 fps sur 31 s, aucune image au-delà de 25 ms ; intro 8,6 W et CPU 104 °C (18/10) | 6889982e0a (720p/1080i à 60 Hz) obligatoire, sinon 50 fps comme l'amont | 2026-10-28 | 619c031ac4 |
| XIII (USA, EU) | 🟠 Menus/intro | menu, création de profil | 59,9 fps, 2,6-3,5 W, CPU 59 °C | aucun défaut vu | 2026-10-18 | 6a72f0528e (série s3) |
| Ninja Gaiden Black (EU) | 🟠 Menus/intro | intro (combat contre le démon) | 59,0 fps sur 31 s, 3 images au-delà de 34 ms, pire 100 ms ; sans la compilation asynchrone 52,1 fps, 50 au-delà de 34 ms, pire 325 ms, même avec le cache chaud | image correcte avec la compilation asynchrone | 2026-10-28 | 619c031ac4 |
| Riddick Butcher Bay (EU) | 🟠 Menus/intro | intro | 59,9 fps sur 31 s, aucune image au-delà de 25 ms | aucun défaut vu | 2026-10-28 | 619c031ac4 |
| Fable (EU) | 🟠 Menus/intro | intro | 30,0 fps réguliers sur 33 s | cadence de l'intro, à revoir en jeu | 2026-10-28 | 619c031ac4 |
| Psychonauts (EU) | 🟠 Menus/intro | intro | 29,9 fps réguliers sur 33 s | cadence de l'intro, à revoir en jeu | 2026-10-28 | 619c031ac4 |
| Sonic Heroes (EU) | 🔴 Ne marche pas | bloqué au démarrage | aucune image du jeu en 2 min | reste sur un dégradé rouge, vert et jaune, sans flip ; identique sur l'APK master (amont) | 2026-10-28 | 619c031ac4 |
| 007 Everything or Nothing, Capcom Classics 1 et 2, Castlevania Curse of Darkness, FIFA Street 2, Harry Potter Quidditch, Headhunter Redemption, Hulk, Tomb Raider Legend, Legend of Spyro, Mafia, Max Payne, Midnight Club 3, MotoGP 2, PES5, Street Fighter Anniversary, Top Spin | ⚪ Non testé | | | sur la carte, jamais lancés | | |

La série s3 a tourné sur un build local repris tel quel dans 6a72f0528e ; seul MotoGP a été remesuré sur l'APK exacte.
