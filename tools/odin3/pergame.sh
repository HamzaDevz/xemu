#!/bin/zsh
# pergame.sh <disc file> key=value...: per-game settings of the odin3 app, as its per-game screen writes them
# (x1box_per_game_settings.xml, key game_override:<sha256 of the lowercased file name>:<pref>); value "-" removes
# the key. ES-DE launches use the file name as the game's key too. Example:
#   pergame.sh "Burnout 3 - Takedown (Europe) (Fr,De,It).iso" setting_core=hakux setting_surface_scale=5
A=~/Library/Android/sdk/platform-tools/adb
PKG=${PKG:-com.izzy2lost.x1box.odin3}
P=shared_prefs/x1box_per_game_settings.xml
DISC=$1; shift
cur=$($A shell "run-as $PKG cat $P 2>/dev/null")
[ -n "$cur" ] || cur="<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
</map>"
new=$(print -r -- "$cur" | python3 -I -c '
import hashlib, re, sys
from xml.sax.saxutils import escape
xml = sys.stdin.read()
gid = hashlib.sha256(sys.argv[1].strip().lower().encode()).hexdigest()
for kv in sys.argv[2:]:
    k, v = kv.split("=", 1)
    name = "game_override:%s:%s" % (gid, k)
    xml = re.sub(r"\s*<string name=\"%s\">[^<]*</string>" % re.escape(name), "", xml)
    if v != "-":
        xml = xml.replace("</map>", "    <string name=\"%s\">%s</string>\n</map>" % (name, escape(v)))
print(xml)
' "$DISC" "$@") || exit 1
$A shell am force-stop $PKG
print -r -- "$new" | $A shell "run-as $PKG sh -c 'cat > $P && chmod 660 $P'"
$A shell "run-as $PKG cat $P" | grep -c 'game_override:' | sed 's/^/per-game keys: /'
