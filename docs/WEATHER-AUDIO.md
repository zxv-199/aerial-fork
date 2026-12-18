# FastTV weather audio

The eight rain tracks in `app/src/main/res/raw/weather_soft_*.ogg` and `weather_rain_*.ogg` use two field recordings listed as public domain on Wikimedia Commons.

- [SV100344.ogg](https://commons.wikimedia.org/wiki/File:SV100344.ogg), credited to Shizhao by Commons. Original SHA-256 `9b450ab63ee42a5225a46f8ab2737f46d9f5c8a62bb270c93efdf9f3d4e9ce5e`.
- [Rain (1).ogg](https://commons.wikimedia.org/wiki/File:Rain_(1).ogg), ezwa, PDSounds recording 682. Original SHA-256 `31efcbe952a3989a9276774e2d7be61a2dc98fdd785a94d1435fc19cda9a84d1`.

Each mode has four 26-second loops. Filtering reduces wind and hiss. Each layer has a two-second equal-power overlap at the loop point. The layer balance, playback speed and loudness follow rain intensity. The quiet mix rolls off high frequencies more gently. The separate thunder effect is synthesized.

Keep each file below the SoundPool decoded sample limit. At 16 kHz, mono, 16-bit PCM, each rain loop takes 832,000 bytes before overhead. Only the active loop is loaded. Storm also loads the short thunder sample.
