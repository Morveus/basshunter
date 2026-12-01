# Basshunter

Générateur de signaux sinusoïdaux pour Android TV : une fréquence fixe ou un
balayage lent de 0 à 20 000 Hz, envoyé sur un ou plusieurs canaux d'une sortie
multicanal. Il sert à repérer les fréquences de résonance d'une pièce ou d'un
système audio, en montant petit à petit depuis 1 Hz.

## Fonctions

- **Plage complète** : 0 à 20 kHz en échelle logarithmique, pas de 1/96
  d'octave.
- **Basses fines** : 1 à 100 Hz en échelle linéaire, au dixième de hertz
  (plage de départ, à 1 Hz).
- **Balayage** : en Hz/s sur les basses fines (0,05 à 2), en octaves par
  minute sur la plage complète (0,25 à 8). Il s'arrête en haut de la plage.
- **Niveau** : −30 dBFS par défaut, de −60 à −6 dBFS, affiché en rouge
  au-dessus de −18. Le premier son de chaque séance demande une confirmation.
- **Canal** : caissons (LFE), toutes les enceintes, ou une enceinte précise.
- **Repères** : les fréquences notées sont conservées d'une séance à l'autre,
  affichées sur la barre et sur la courbe des 60 dernières secondes.

## Commandes à la télécommande

| Touche | Effet |
| --- | --- |
| ▲ ▼ | choisir la ligne : Fréquence, Plage, Balayage, Niveau, Canal, Marquer, Repères |
| ◀ ▶ | régler la ligne choisie ; maintenu sur la fréquence, le pas accélère |
| OK | son marche ou arrêt, changement de plage, balayage, noter un repère, revenir à un repère |
| OK maintenu sur un repère | le supprimer |
| ⏯ | lancer ou mettre en pause le balayage |
| ☰ | noter la fréquence actuelle |
| ⏪ ⏩ | fréquence plus basse ou plus haute, quelle que soit la ligne |
| Retour | coupe le son en fondu ; un second appui quitte |

## Sortie audio

L'appli ouvre une `AudioTrack` PCM 16 bits à 48 kHz en 7.1
(`CHANNEL_OUT_7POINT1_SURROUND`), en lecture directe quand l'appareil la
propose (`AudioTrack.isDirectPlaybackSupported`), sinon en 5.1, sinon en
stéréo. Le signal n'est écrit que sur les canaux choisis, dans l'ordre
entrelacé d'Android : FL, FR, C, LFE, BL, BR, SL, SR (le LFE est le
quatrième canal).

- Le PCM 16 bits est utilisé parce que, sur de nombreux boîtiers Android TV,
  le PCM flottant passe par le mixeur stéréo et perd le LFE.
- Un bandeau indique le mode réellement obtenu : vert pour une sortie
  multicanal directe, rouge pour une sortie stéréo mixée (sortie surround
  désactivée dans les réglages de l'appareil).
- La piste reste ouverte en silence tant que l'appli est au premier plan,
  pour démarrer sans délai, et se ferme dès qu'elle passe en arrière-plan.
- Un processeur audio applique souvent sa gestion des basses au LFE
  (passe-bas vers 120 Hz, +10 dB). Pour tester au-dessus, choisir « Toutes
  les enceintes » ou une enceinte précise.

La synthèse évite les clics : phase continue, fréquence lissée en échelle
logarithmique (40 ms), gain lissé canal par canal (25 ms), extinction
progressive sous 1 Hz (0 Hz est un silence, jamais une tension continue).

**Prudence** : commencer à faible volume. Sous 20 Hz le son s'entend peu,
mais les haut-parleurs déplacent beaucoup d'air.

## Compiler

Prérequis : JDK 17 et le SDK Android (API 36).

```bash
./gradlew testDebugUnitTest      # tests unitaires
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew assembleRelease` signe la variante release avec le keystore
indiqué par `BASSHUNTER_KEYSTORE` (mots de passe et alias par
`BASSHUNTER_STORE_PASSWORD`, `BASSHUNTER_KEY_ALIAS` et
`BASSHUNTER_KEY_PASSWORD`), ou à défaut avec la clé debug
standard d'Android.

Android 8.0 (API 26) minimum. L'appli apparaît dans le lanceur Android TV.
