"""Run with Cyber Craft Stable Audio's Python and .audio-work/lib after switch_audio.json."""
import soundfile as sf
import numpy as np

audio, rate = sf.read("build/switch_raw.wav")
mono = audio.mean(axis=1)[:int(rate * .65)]
mono *= .8 / np.max(np.abs(mono))
mono[-2205:] *= np.linspace(1, 0, 2205)
sf.write("src/main/resources/assets/solarion/sounds/switch.ogg", mono, rate, subtype="VORBIS")
