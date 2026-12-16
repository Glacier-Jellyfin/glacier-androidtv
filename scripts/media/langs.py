"""The languages of the website and store media, and how each one is named in file names.

One table for capture-website-media.py, make-promo-video.py, promo/film.py and promo/layers/*.py. A language code is the
lowercase website folder name (website/pt-br), so "en", "de", "es", "fr", "nl", "it", "pt-br", "pt-pt", "pl", "hu", "ro", "zh-cn".

    suffix("pt-br")        "-pt-br"   website assets and takes: demo-pt-br.mp4, library-pt-br.mp4 (English: "")
    layer_suffix("pt-br")  "_pt_br"   folders of the layers and the Blender plates: LIB_pt_br, wall2lib_pt_br (English: "")
    layer_suffix("zh-cn")  "_zh_cn"

pl, hu, ro and zh-cn need more than the fonts of the first eight languages (the Latin subsets in website/assets/fonts have no
ł ą ő ű ș ț and no Chinese): see FULL_FONT_LANGS and CJK_LANGS.
"""
from __future__ import annotations

LANGS = ("en", "de", "es", "fr", "nl", "it", "pt-br", "pt-pt", "pl", "hu", "ro", "zh-cn")

# Languages whose letters are not all in the Latin subsets of the website's Bricolage Grotesque and Caveat: the film type uses the
# complete fonts for them (make-promo-video.py BRICOLAGE and CAVEAT). The other languages keep the website's fonts.
FULL_FONT_LANGS = ("pl", "hu", "ro", "zh-cn")
# Languages in Chinese characters: their captions are set in Noto Sans SC (make-promo-video.py NOTO_SC), without letter spacing.
CJK_LANGS = ("zh-cn",)

# Fastlane store locale (fastlane/metadata/android/<locale>)
STORE_LOCALES = {"en": "en-US", "de": "de-DE", "es": "es-ES", "fr": "fr-FR", "nl": "nl-NL", "it": "it-IT",
                 "pt-br": "pt-BR", "pt-pt": "pt-PT",
                 "pl": "pl-PL", "hu": "hu-HU", "ro": "ro", "zh-cn": "zh-CN"}

# Tag of the app's UiLanguage (core/data .../settings/ProfileSettings.kt)
UI_TAGS = {"en": "en", "de": "de", "es": "es", "fr": "fr", "nl": "nl", "it": "it", "pt-br": "pt-BR", "pt-pt": "pt-PT",
           "pl": "pl", "hu": "hu", "ro": "ro", "zh-cn": "zh-CN"}


def suffix(lang: str) -> str:
    """Suffix of take and website file names (empty for English)."""
    return "" if lang == "en" else f"-{lang}"


def layer_suffix(lang: str) -> str:
    """Suffix of layer and plate folders (empty for English)."""
    return "" if lang == "en" else "_" + lang.replace("-", "_")


def snapshot(lang: str) -> str:
    """Name of the emulator snapshot of a language."""
    return "signed-in-family" + suffix(lang)
