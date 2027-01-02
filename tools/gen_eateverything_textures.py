#!/usr/bin/env python3
"""Generate Eat Everything's item and block textures (stdlib only).

Most foods are hand-drawn pixel maps below (one map per animal, drawn once and colored twice: raw and cooked), in the
style of the original squid/parrot sprites: flat, a few tones, a soft outline in a darker shade of the food itself (no
black outlines). The bottled ingredients, coleslaw, seeds, glow squid and the peppercorn vine recolor vanilla textures.
Re-run after editing; don't hand-edit the PNGs.

    python3 tools/gen_eateverything_textures.py [--sheet out.png]   # sheet needs ImageMagick
"""
import glob, subprocess, sys, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_item_textures import read_png, write_png  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "mods/eateverything/src/main/resources/assets/eateverything/textures"
ITEM, BLOCK = RES / "item", RES / "block"
# the Eat Everything + Rubies synergy's burr mill products
SYN = ROOT / "synergies/syn_eateverything_rubies/src/main/resources/assets/syn_eateverything_rubies/textures/item"

# the Briars + Eat Everything synergy's Kudzu Chips
SYN_BRIARS = ROOT / "synergies/syn_briars_eateverything/src/main/resources/assets/syn_briars_eateverything/textures/item"

# ---- palettes: O outline, d shade, m main, h highlight, H bright, f fat, F fat shade, b/B bone ------------------------
BONE = {"b": 0xF2EAD6, "B": 0xCFC2A2}
RAW_RED = {"O": 0x9A3030, "d": 0xB8403E, "m": 0xD4564E, "h": 0xE87C70, "H": 0xF5A89C, "f": 0xF4D2CA, "F": 0xDDB0A8, **BONE}
RAW_DARK = {"O": 0x6A1E28, "d": 0x862A36, "m": 0xA63A46, "h": 0xC25664, "H": 0xD87C88, "f": 0xEAC0C0, "F": 0xCCA0A2, **BONE}
RAW_PINK = {"O": 0xB86870, "d": 0xCC8088, "m": 0xE2A4AA, "h": 0xF0C2C4, "H": 0xFADADA, "f": 0xFFF2EE, "F": 0xE8D2D0, **BONE}
RAW_ROSE = {"O": 0xA84850, "d": 0xC2606A, "m": 0xD88088, "h": 0xEAA2A6, "H": 0xF6C6C6, "f": 0xFAE6E0, "F": 0xE6C8C2, **BONE}
COOKED = {"O": 0x4E2C1A, "d": 0x6E4024, "m": 0x8C5632, "h": 0xAA7044, "H": 0xC88E5C, "f": 0xD2AA74, "F": 0xB08656, **BONE}
GOLDEN = {"O": 0x7C4A1E, "d": 0x9E6430, "m": 0xC08040, "h": 0xDA9E5A, "H": 0xEDBC7A, "f": 0xF4D69A, "F": 0xD8B070, **BONE}
ROAST = {"O": 0x5C3218, "d": 0x7C4626, "m": 0xA0603A, "h": 0xBE7E50, "H": 0xD89C6A, "f": 0xE2BC84, "F": 0xC09A64, **BONE}


def pal(base, **extra):
    return {**base, **{k: v for k, v in extra.items()}}


SPRITES = {}  # name -> 16x16 rows of RGBA


def draw(name, rows, palette, mirror=False):
    rows = [r[::-1] if mirror else r for r in rows]
    assert len(rows) <= 16 and all(len(r) <= 16 for r in rows), (name, [len(r) for r in rows])
    rows = rows + ["." * 16] * (16 - len(rows))
    out = []
    for r in rows:
        r = r.ljust(16, ".")
        line = []
        for ch in r:
            if ch in ". ":
                line.append((0, 0, 0, 0))
            else:
                c = palette[ch]
                line.append(((c >> 16) & 255, (c >> 8) & 255, c & 255, 255))
        out.append(line)
    SPRITES[name] = out


def pair(raw, cooked, rows, raw_pal, cooked_pal, mirror=False):
    if raw: draw(raw, rows, raw_pal, mirror)
    if cooked: draw(cooked, rows, cooked_pal, mirror)


# ---- animal foods -----------------------------------------------------------------------------------------------------
STEAK = [
    "................",
    "................",
    "................",
    "......OOOOO.....",
    "....OOmhhmmOO...",
    "...OmhHhmmfmmO..",
    "..OmhhmmmffmmdO.",
    "..OmhmmmfmmmmdO.",
    ".OmmmmffmmmmddO.",
    ".OmmmfmmmmmddO..",
    ".OdmmmmmmmdddO..",
    "..OddmmmddddO...",
    "...OOddddOOO....",
    ".....OOOO.......",
]
pair("raw_horse", "horse_steak", STEAK, RAW_DARK, COOKED)

BEAR = [
    "................",
    "................",
    ".....FFFFFF.....",
    "...FFffffffFF...",
    "..FffmmmmmmffF..",
    "..fmmhhmmmmmmfF.",
    ".OfmhhmmmmmmmdF.",
    ".OmmhmmmfmmmmdF.",
    ".OmmmmmffmmmddF.",
    ".OdmmmmfmmmmddO.",
    "..OdmmmmmmddddO.",
    "..OOddmmmdddOO..",
    "....OOddddOO....",
    "......OOOO......",
]
pair("raw_bear", "bear_steak", BEAR, RAW_RED, COOKED)

# a drumstick-like forearm, hand and all, with a scrap of the default skin's teal sleeve at the cut end
PLAYER = [
    "................",
    "..........O.O...",
    ".........OhOhO..",
    ".........OhmhmO.",
    "........OhmmmmO.",
    "........OmmmmO..",
    ".......OhmmdO...",
    "......OhmmdO....",
    ".....OhmmdO.....",
    "...ttOmmdO......",
    "..tTttTdO.......",
    "..ttTttTO.......",
    ".bBttTttT.......",
    ".BbBTttT........",
    "..Bb.TT.........",
]
pair("raw_player", "cooked_player", PLAYER, pal(RAW_ROSE, m=0xD8A07C, h=0xEBBE9C, d=0xB87C5C, O=0x8A5238, t=0x2FA8A8, T=0x1C7C80),
     pal(ROAST, t=0x2C5E58, T=0x1C403C))

CHOP = [
    "................",
    "............bb..",
    "...........bbB..",
    "..........bbB...",
    ".........bbB....",
    "......OObbB.....",
    "....OOmhbBO.....",
    "...OmhhmmmfO....",
    "..OmhmmmmffmO...",
    "..OmhmmmffmmdO..",
    "..OmmmmfmmmmdO..",
    "..OdmmmmmmmddO..",
    "...OddmmmdddO...",
    "....OOddddOO....",
    "......OOOO......",
]
pair("raw_llama", "cooked_llama", CHOP, RAW_ROSE, ROAST)

RACK_CHOP = [
    "................",
    "................",
    ".....OOOOOO.....",
    "...OOmmhhmmOO...",
    "..OmmhHhmmmmmO..",
    ".bOmhhmmmmmmfFO.",
    "bbOmhmmmmmmmfFO.",
    "bBOmmmmmmmmmfFO.",
    ".bOmmmmmmmmdfFO.",
    "..OdmmmmmmddfO..",
    "...OddmmmddfFO..",
    "....OOddddOOO...",
    "......OOOO......",
]
pair("raw_wolf", "cooked_wolf", RACK_CHOP, RAW_RED, COOKED)

HUMP = [
    "................",
    "................",
    "................",
    "......OOOO......",
    "....OOffffOO....",
    "...OffHHfffFO...",
    "..OffHffffffFO..",
    "..OfffffffffFO..",
    ".OffffffffffFFO.",
    ".OFfffffffffFFO.",
    ".OmmmmmmmmmmmdO.",
    ".OmhmmmmmmmmddO.",
    "..OddmmmmmdddO..",
    "...OOOOOOOOOO...",
]
pair("raw_camel_hump", "roast_camel_hump", HUMP,
     pal(RAW_RED, O=0xA07050, f=0xF2DCC0, F=0xD8BC98, H=0xFFF4E4),
     pal(ROAST, O=0x6A3A1A, f=0xD49650, F=0xB07434, H=0xEEC080))

SHANK = [
    "................",
    "................",
    "..........OOO...",
    "........OOmmhO..",
    ".......OmmhhmO..",
    "......OmmhmmmdO.",
    ".....OmmmmmmmdO.",
    "....OmmfmmmmdO..",
    "...OmmfmmmmddO..",
    "...OmmmmmmddO...",
    "..OdmmmmdddO....",
    "..ObdddddOO.....",
    ".bbBOOOOO.......",
    "bbB.............",
    ".B..............",
]
pair("raw_goat", "roast_goat", SHANK, RAW_ROSE, ROAST)

# a standing rib roast: rib bones up top, a fat cap, crust and a pink middle
PRIME_RIB = [
    "................",
    "..b...b...b.....",
    "..bB..bB..bB....",
    "..bB..bB..bB....",
    "..bBffbBffbBff..",
    ".cffffffffffffc.",
    ".ccmmmmmmmmmmcc.",
    ".cmmhhmmmmmmmdc.",
    ".cmhHhmmmmmmmdc.",
    ".cmhhmmmmmmmddc.",
    ".cmmmmmmmmmmddc.",
    ".cmmmmmmmmmdddc.",
    ".ccmmmmmmmdddcc.",
    "..cccccccccccc..",
]
pair("raw_ravager", "ravager_roast", PRIME_RIB, pal(RAW_DARK, c=0x6A1E28), pal(RAW_ROSE, c=0x4E2C1A, f=0xD8AE74, m=0xE08890, d=0xC2606A))

# a slab off the breast: fat cap on top, the cut side to the front, its upper edge (r) the smoke ring once cooked
BRISKET = [
    "................",
    "................",
    "................",
    "....OOOOOO......",
    "..OOffHffFOOO...",
    ".OffHHfffffffOO.",
    ".OfHfffffffHffFO",
    ".OrfffffFffffFFO",
    ".OmrrrffffffFrdO",
    ".OmhmmrrrrrrrmdO",
    ".OmhhmmmfmmmmddO",
    ".OdmmfmmmmhmmddO",
    "..OOdmmmmmmfddO.",
    "....OOOdddddOO..",
    ".......OOOOO....",
]
# ...out of the brine: peppercorns (k), mustard seeds (y) and a bay leaf (g, G) stuck to the fat
BRINED = BRISKET[:]
BRINED[4] = "..OOfkHffFOOO..."
BRINED[5] = ".OffHHffgggyfOO."
BRINED[6] = ".OfyffkgGGgHkfFO"
BRINED[7] = ".OrfkffgggffyFFO"
pair("raw_testifibrisket", "testifibrisket", BRISKET, pal(RAW_RED, r=0xD4564E, f=0xF6E2D2, F=0xDFC2AE, H=0xFFF4EA),
     pal(COOKED, O=0x2E1A12, f=0x5A3420, F=0x46281A, H=0x7C4C30, r=0xC4645A, m=0x9A6440, h=0xB67E54, d=0x764828))
CURED = dict(k=0x2C2622, y=0xD8A838, g=0x6E8A3C, G=0x4C6628)
pair("raw_brined_testifibrisket", "brined_testifibrisket", BRINED,
     pal(RAW_PINK, O=0x8E3C4E, d=0xB0506A, m=0xCA6A80, h=0xDE8C9C, r=0xCA6A80, f=0xF0E6CE, F=0xD6C6A4, H=0xFCF6E4, **CURED),
     pal(COOKED, O=0x5A2A22, d=0x98504A, m=0xB8685E, h=0xCE8678, r=0xC87468, f=0xD2A468, F=0xB08248, H=0xE6C28C, **CURED))

DRUMSTICK = [
    "................",
    "................",
    "................",
    ".........OOOO...",
    "........OmhhmO..",
    ".......OmhHhmdO.",
    "......OmhhmmmdO.",
    "......OmmmmmddO.",
    ".......OmmmddO..",
    "......bOdddOO...",
    ".....bbBOOO.....",
    "....bbB.........",
    "..bbbB..........",
    ".bbbB...........",
    "..bB............",
]
RIBS = [
    "................",
    "................",
    "................",
    "...OOOOOOOOOO...",
    "..OmhhmmmmmmmO..",
    ".OmhHhmmmmmmmdO.",
    ".OmhmmmmmmmmmdO.",
    ".OmmmmmmmmmmddO.",
    ".ObmmbmmbmmbddO.",
    "..bOObOObOObOO..",
    "..bB.bB.bB.bB...",
    "...b..b..b..b...",
]
pair("raw_fox", "cooked_fox", RIBS, RAW_ROSE, GOLDEN)
pair("raw_cat", "cooked_cat", DRUMSTICK, RAW_PINK, GOLDEN, mirror=True)

PANDA = [
    "................",
    "................",
    "................",
    "....kkkkkkkk....",
    "..kkKKKKKKKKkk..",
    ".kKKwwwwwwwwKKk.",
    ".Owwwwwwwwwwwwd.",
    ".OmhhmmmmmmmmdO.",
    ".OmhmmmmmmmmmdO.",
    ".OWwwwwwwwwwwWO.",
    ".OmmmmmmmmmmddO.",
    ".OdmmmmmmmmdddO.",
    "..OdddddddddOO..",
    "...OOOOOOOOOO...",
]
pair("raw_panda", "cooked_panda", PANDA,
     pal(RAW_RED, k=0x1C1C22, K=0x34343E, w=0xF6F2EE, W=0xDAD4CE),
     pal(COOKED, k=0x1E120C, K=0x3A2416, w=0xE6C496, W=0xC8A070))

SHELL = [
    "................",
    "................",
    "................",
    "......SSSS......",
    "....SSssssSS....",
    "...SsSssSssSS...",
    "..SssSssSssSsS..",
    "..SsSssSssSssS..",
    ".SssSssSssSssSS.",
    ".SsSssSssSssSsS.",
    ".OmmmhmmmmmmmdO.",
    ".OmhmmmmmmmmddO.",
    "..OddddddddddO..",
    "...OOOOOOOOOO...",
]
pair("raw_armadillo", "cooked_armadillo", SHELL,
     pal(RAW_PINK, s=0xC98E86, S=0x9A5E5A),
     pal(GOLDEN, s=0xA8683E, S=0x6E3E22))

# a mossy roast: the sniffer's moss baked on top as a herb crust, tied with string
ROAST_JOINT = [
    "................",
    "................",
    "......gggg......",
    "....gGggGgggg...",
    "...gggGgggGggg..",
    "..OgGgggGgggGgO.",
    ".OmwmhhmmmmwmmdO",
    ".OmwhHhmmmmwmmdO",
    ".OmwhhmmmmmwmmdO",
    ".OmwmmmmmmmwmddO",
    ".OdwmmmmmmmwmddO",
    "..OwddmmmmdwddO.",
    "...OOOOOOOOOOOO.",
]
pair("raw_sniffer", "sniffer_roast", ROAST_JOINT,
     pal(RAW_RED, w=0xEEE6D8, g=0x6CAA3E, G=0x3E7A26, m=0xD86A4A, h=0xEE8E6A),
     pal(ROAST, w=0xE8DCC4, g=0x6A7A30, G=0x46501C))

BAT = [
    "................",
    "................",
    "................",
    "......k..k......",
    "......kkkk......",
    "......kekek.....",
    "w.....kkkk.....w",
    "ww...wkkkkw...ww",
    "wWw.wWkkkkWw.wWw",
    "wWWwWWWkkWWWwWWw",
    ".wWWWWWkkWWWWWw.",
    "..wWW.wWWw.WWw..",
    "...w...ww...w...",
]
draw("raw_bat", BAT, {"k": 0x5A4030, "e": 0x2A1410, "w": 0x2E221C, "W": 0x6A4E40})

STRIDER_LEGS = [
    "................",
    "...OO......OO...",
    "..OhmO....OmhO..",
    "..OmmO....OmmO..",
    "..OmgO....OgmO..",
    "..OmmO....OmmO..",
    "..OgmO....OmgO..",
    "..OmmO....OmmO..",
    "..OmgO....OgmO..",
    "..OmmO....OmmO..",
    "..OgmO....OmgO..",
    "..OmmO....OmmO..",
    ".OddddO..OddddO.",
    ".OOOOOO..OOOOOO.",
]
draw("seared_strider", STRIDER_LEGS, {"O": 0x4A1220, "d": 0x6E1C2E, "m": 0xA42E44, "h": 0xE07050, "g": 0x3A0E18})

# a dolphin's dorsal fin: gray skin, cut meat at the base
FILLET = [
    "................",
    "................",
    "............SS..",
    "..........SSsS..",
    ".........SshsS..",
    "........SshsS...",
    ".......SshssS...",
    "......SshsssS...",
    ".....SshssssS...",
    "....SshsssssSS..",
    "...SshsssssssS..",
    "..SshssssssssSS.",
    ".SssssssssssssS.",
    ".OmmhmmmmmmmmdO.",
    "..OOOOOOOOOOOO..",
]
pair("raw_dolphin", "cooked_dolphin", FILLET, pal(RAW_DARK, s=0x7A8A9A, S=0x4E5C6C, h=0xA4B2C0), pal(COOKED, s=0x7A5A3E, S=0x4A3020, h=0x9C7A56))

AXOLOTL = [
    "................",
    "................",
    "................",
    "..g.g...........",
    "...gg...........",
    ".gg.OOOO........",
    "...OmhmmOOOOO...",
    "..OmkmmmmmmmmOO.",
    "..OmmmmmmmmmmmmO",
    "...OddmmmmmmmdO.",
    "....OmOOOOOmOO..",
    "...OmmO..OOmmO..",
    "...OOO.....OOO..",
]
pair("raw_axolotl", "cooked_axolotl", AXOLOTL,
     pal(RAW_PINK, k=0x3A2A3A, g=0xD86890),
     pal(GOLDEN, k=0x2A1A10, g=0x9E4A2A))

# a piece of turtle still in its shell; cooked, the shell is the bowl
TURTLE = [
    "................",
    "................",
    "................",
    "......GGGG......",
    "....GGgggGGG....",
    "...GgGGgGGgGG...",
    "..GggGggGggGgG..",
    "..GgGGgGGgGGgG..",
    ".GgggGggGggggGG.",
    ".OmmmhmmmmmmmdO.",
    ".OmhmmmmmmmmddO.",
    "..OddddddddddO..",
    "...OOOOOOOOOO...",
]
draw("raw_turtle", TURTLE, pal(RAW_PINK, g=0x5AA040, G=0x3A7428))
TURTLE_SOUP = [
    "................",
    "................",
    "................",
    "................",
    "...OOOOOOOOOO...",
    ".OsshssssSsshsO.",
    ".GsSsssshssSssG.",
    ".GgGsssssssssGG.",
    ".GggGGgGGgGGgGG.",
    "..GgGggGggGgGG..",
    "...GGgGGgGGgG...",
    ".....GGGGGG.....",
]
draw("turtle_soup", TURTLE_SOUP, {"O": 0x6A7A2A, "s": 0xB8B04A, "S": 0x96902E, "h": 0xC08040, "g": 0x5AA040, "G": 0x3A7428})

# two legs side by side, thigh up, shin down, webbed foot
FROG = [
    "................",
    "................",
    ".OOO......OOO...",
    "OmhmO....OmhmO..",
    "OmhmmO...OmhmmO.",
    ".OmmmmO...OmmmmO",
    "..OmmmO....OmmmO",
    "...OmdO.....OmdO",
    "..OmdO.....OmdO.",
    ".OmdO.....OmdO..",
    ".OddO.....OddO..",
    "OtttO....OtttO..",
    ".t.t......t.t...",
]
pair("frog_legs", "cooked_frog_legs", FROG, pal(RAW_PINK, t=0xB8A070), pal(GOLDEN, t=0x7C5A2A))

BEE = [
    "................",
    "................",
    "................",
    "................",
    "......ww.ww.....",
    ".....wWWwWWw....",
    "......wwwww.....",
    "....OOOOOOOO....",
    "....OeykkyykO...",
    "....OyykkyykOk..",
    "....OyykkyykO...",
    "....OOOOOOOO....",
]
draw("raw_bee", BEE, {"O": 0x6A4A10, "y": 0xF2C33A, "k": 0x3A2A1A, "e": 0x1A1010, "w": 0xD8F0F8, "W": 0xF4FCFF})
draw("roasted_bee", BEE, {"O": 0x4A2A0C, "y": 0xC0782A, "k": 0x2A1608, "e": 0x100804, "w": 0xC09868, "W": 0xD8B488})

SILVERFISH = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..OOOO..........",
    ".OsSssOOOO......",
    ".OesSsSsSsOOO...",
    ".OssSsSsSsSssOO.",
    ".OsSssSsSsSsOO..",
    "..OOOOOOOOOO....",
]
draw("raw_silverfish", SILVERFISH, {"O": 0x5E6672, "s": 0xB4BCC4, "S": 0x8A929C, "e": 0x2A2E34})
draw("fried_silverfish", SILVERFISH, {"O": 0x6A3E1A, "s": 0xD8A050, "S": 0xB07830, "e": 0x2A1608})

ENDERMITE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "....OOOOOOO.....",
    "...OesSspSsO....",
    "...OssSssSssO...",
    "...OspSssSpsO...",
    "....OOOOOOOO....",
]
draw("endermite", ENDERMITE, {"O": 0x140C1C, "s": 0x3A2A4A, "S": 0x24182E, "p": 0x9A5AB8, "e": 0xE07CF0})

LEG = [
    "................",
    "..............O.",
    ".............OmO",
    "............OmdO",
    "...........OmdO.",
    "..........OmdO..",
    ".........OhmdO..",
    "........OhmmO...",
    ".......OhmO.....",
    "......OhmO......",
    ".....OhmmO......",
    "....OhmdO.......",
    "...OmmdO........",
    "..OmmdO.........",
    ".OmdO...........",
    "..OO............",
]
pair("spider_leg", "cooked_spider_leg", LEG,
     {"O": 0x1E1A1A, "m": 0x4A3E3A, "d": 0x342A28, "h": 0x6E5650},
     {"O": 0x7A2214, "m": 0xD0503A, "d": 0xA8382A, "h": 0xF2B49A})

# ---- coleslaw ingredients ---------------------------------------------------------------------------------------------
CABBAGE = [
    "................",
    "................",
    ".....OOOOOO.....",
    "...OOllLlllOO...",
    "..OlLlllLlllLO..",
    "..OlhhlLllllLO..",
    ".OlhHhlLlllllLO.",
    ".OlhhllLllLlllO.",
    ".OLllLlLlLllldO.",
    ".OlLllLLLlllddO.",
    ".OllLlllllLdddO.",
    "..OlllLllldddO..",
    "..OOdlllLdddOO..",
    "....OOOOOOOO....",
]
draw("cabbage", CABBAGE, {"O": 0x3E6A2A, "l": 0x9CCB6A, "L": 0xD4EEA8, "h": 0xC0E290, "H": 0xE6F6C8, "d": 0x6E9E46})

PEPPERCORNS = [
    "................",
    "................",
    "................",
    ".......gg.......",
    "......gG........",
    "....kkkG.kk.....",
    "...kKhk.kKhk....",
    "...kKKk.kKKk....",
    "....kk.kk.kk....",
    "......kKhk......",
    "......kKKk..kk..",
    ".......kk..kKhk.",
    "...........kKKk.",
    "............kk..",
]
draw("peppercorns", PEPPERCORNS, {"k": 0x2A1A16, "K": 0x5A3426, "h": 0xA8786A, "g": 0x5E7A34, "G": 0x3E5A22})

# a wooden bowl heaped with creamy slaw: pale cabbage shreds in dressing, carrot and red cabbage strands
COLESLAW = [
    "................",
    "................",
    "................",
    "................",
    "......ocwpw.....",
    "....cpcocwpoc...",
    "..wowcpcocgpow..",
    ".AcwowcpcwpwgoE.",
    ".AFwcwcwgwcpcFE.",
    ".AGFFFFFFFFFFHE.",
    "..JGGGGGGGGGHIE.",
    "...EEHGGGGGHEE..",
    ".....EEEEEE.....",
]
draw("coleslaw", COLESLAW, {"w": 0xF6F0DA, "c": 0xDCEBB4, "g": 0x9CC86A, "o": 0xF08A2A, "p": 0x9A4AA0,
                            "A": 0x3F2B0B, "E": 0x1F1502, "F": 0x45320D, "G": 0x714F0F, "H": 0x533909, "I": 0x3A2706, "J": 0x302109})

YEAST = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "........y.......",
    "......y..d.y....",
    "....d..yh.y.....",
    "...y.yhd.yd.y...",
    "..y.dy.yhy.yd.d.",
    ".y.yhdyy.dyhy.y.",
    "..dyydhyydyydy..",
    ".yhdyyhdyyhdyyd.",
    "..ddddddddddd...",
]
draw("yeast", YEAST, {"y": 0xE2CC96, "d": 0xB89A62, "h": 0xF6EAC6})

# burr mill products (synergy with Rubies): ground piles like yeast, and oil drops
draw("syn/mustard_powder", YEAST, {"y": 0xE8C22E, "d": 0xB8901A, "h": 0xFAE27A})
draw("syn/black_pepper", YEAST, {"y": 0x3E3230, "d": 0x241C1A, "h": 0x6E5E58})
OIL_DROPS = [  # a glossy amber drop and a smaller one beside it
    "................",
    "...........o....",
    ".....o.....o....",
    ".....o....omo...",
    "....omo...omo...",
    "....omo..oymdo..",
    "...oymdo.ohmdo..",
    "..ohymmdo.oddo..",
    "..ohymmdo..oo...",
    ".ohwymmmdo......",
    ".ohyymmmdo......",
    ".oyymmmddo......",
    "..odmmddo.......",
    "...odddo........",
    "....ooo.........",
    "................",
]
draw("syn/oil_drops", OIL_DROPS, {"o": 0x6B4A12, "d": 0xB07A18, "m": 0xD9A42A, "y": 0xF0C850, "h": 0xFFF0B8, "w": 0xFFFFFF})

# Kudzu Chips (synergy with Briars): crisp fried kudzu leaves, pointed, with a pale midrib and browned rims
draw("syn_briars/kudzu_chips", [
    "........b.......",
    ".......bob......",
    "......bohgb.....",
    ".....bohygob....",
    ".....bghyggb....",
    ".....bgGyGgb....",
    ".b...boGyGob..b.",
    "bobbb.bgyob.bbob",
    "bohhgbbbybbbghob",
    ".bhyggbobbgghyb.",
    ".bggyGgbbgGyygb.",
    ".boGGyGbbGyGGob.",
    "..bogGyobyGgob..",
    "...bboob.boob...",
    ".....bb...bb....",
    "................",
], {"b": 0x4A3A16, "o": 0x94762C, "y": 0xC9BE6A, "g": 0x64832F, "G": 0x465F22, "h": 0x8FAA48})

# ---- crops and wild plants (block textures) ---------------------------------------------------------------------------
GREEN = {"g": 0x5E9E34, "G": 0x3C7422, "l": 0x86C24E, "y": 0xF2D23A, "Y": 0xC8A01E, "p": 0x9AB44A, "P": 0x6E8A2E}
MUSTARD = [
    ["................"] * 11 + [
        "....l......l....",
        "...lgl....lgl...",
        "....G...l..G....",
        "....G..lgl.G....",
        "....G...G..G....",
    ],
    ["................"] * 7 + [
        "...l........l...",
        "..lgl..l...lgl..",
        "...gG.lgl..Gg...",
        "....G..G..lG....",
        "..l.G..G.lgG....",
        ".lgGG..GgG.G.l..",
        "..gG.l.G...Gglg.",
        "...G.gGG...G.g..",
        "...G..GG...G....",
    ],
    ["................"] * 3 + [
        "....pp....pp....",
        "...pPp...pPp.p..",
        "....P..pp..P.pp.",
        "..l.P.pPp..P.P..",
        ".lgGP..P..lP.P..",
        "..gG.l.P.lgG.P..",
        "...G.gGP..GgGP..",
        "...G..G...G..G..",
        "..lG..G.l.G.lG..",
        ".lgG..GlglG.gG..",
        "..gGl.G.G.Gl.G..",
        "...GgGG.G.GG.G..",
        "...G..G.G.G..G..",
    ],
    ["................"] + [
        "...yy.....yy....",
        "..yYyy...yyYy...",
        "...yPy.yy.yP....",
        "..pp.P.yYy.P.yy.",
        "..pPpP..P..P.yYy",
        "....pPp.Pp.PpP..",
        "..l..P.pPp.P.P..",
        ".lgG.P..P.lP.P..",
        "..gG.l.P.lgG.P..",
        "...G.gGP..GgGP..",
        "...G..G...G..G..",
        "..lG..G.l.G.lG..",
        ".lgG..GlglG.gG..",
        "..gGl.G.G.Gl.G..",
        "...GgGG.G.GG.G..",
    ],
]
for i, rows in enumerate(MUSTARD):
    draw(f"block/mustard_stage{i}", rows, GREEN)

CAB = {"g": 0x5E9E34, "G": 0x3C7422, "l": 0x9CCB6A, "L": 0xD4EEA8, "O": 0x4E7A32, "d": 0x76A84A}
CABBAGES = [
    ["................"] * 12 + [
        "....l.....l.....",
        "...lgl...lgl....",
        "....G.....G.....",
        "....G.....G.....",
    ],
    ["................"] * 10 + [
        "...ll.....ll....",
        "..lggl...lggl...",
        "..lgGl.l.lGgl...",
        "...lG.lgl.Gl....",
        "....G..G..G.....",
        "....G..G..G.....",
    ],
    ["................"] * 8 + [
        "..ll.......ll...",
        ".lggl.lll.lggl..",
        ".lgGllgglllGgl..",
        "..lGlgGGglGl....",
        "...lGgllgGl.....",
        "....lgllgl......",
        "....OGGGGO......",
        ".....G..G.......",
    ],
    ["................"] * 5 + [
        ".l.ll.....ll.l..",
        "lgllgl...lglgl..",
        ".lgGlOOOOOlGgl..",
        "..lOlLlllLlOl...",
        ".lOlLllLlllLlO..",
        ".OlLlllLllllLlO.",
        ".OlllLlLlLllldO.",
        ".OLllLLLLllldOg.",
        "lgOlllLllldddOgl",
        ".gGOOddddddOOGg.",
        "..GgGOOOOOOGgG..",
    ],
]
for i, rows in enumerate(CABBAGES):
    draw(f"block/cabbage_stage{i}", rows, CAB)

# wild plants stay low and quiet, so they don't shout from the grass
WILD_MUSTARD = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "......yy........",
    ".....yYy...y....",
    "......G...yYy...",
    "...l..G....G....",
    "..lg..G.l..G....",
    "...gG.GlgG.G.l..",
    "....G.G.G..GlgG.",
    "..l.GgG.G.Gg.G..",
    ".lgG.GG.GGG..G..",
    "..gGGGGGGGGGGG..",
]
draw("block/wild_mustard", WILD_MUSTARD, {"g": 0x5E8A3A, "G": 0x3E6A28, "l": 0x7EA454, "y": 0xD2BE4E, "Y": 0xA8962E})

WILD_CABBAGE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..cc........cc..",
    ".cCcc......cCcc.",
    "cCccCc....cCcCc.",
    ".cCcccc..ccccC..",
    "..ccCccCcCcCc...",
    "...cccCcCcCcc...",
    "....ccCCCCCc....",
    "......cCCCc.....",
]
draw("block/wild_cabbage", WILD_CABBAGE, {"c": 0x7CA294, "C": 0x557E6E})


# ---- recolors of vanilla textures -------------------------------------------------------------------------------------
def vanilla(z, path):
    w, h, px = read_png(z.read(f"assets/minecraft/textures/{path}.png"))
    return [list(r) for r in px]


def rgb(c): return ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)


def lum(p): return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def ramp_recolor(px, ramp, where=lambda x, y, p: True):
    """Map each matching pixel onto ramp (dark -> light) by its brightness rank among the matching colors."""
    cols = sorted({p[:3] for y, r in enumerate(px) for x, p in enumerate(r) if p[3] and where(x, y, p)}, key=lum)
    cmap = {c: ramp[min(len(ramp) - 1, i * len(ramp) // max(1, len(cols)))] if len(cols) > len(ramp)
            else ramp[round(i * (len(ramp) - 1) / max(1, len(cols) - 1))] for i, c in enumerate(cols)}
    return [[rgb(cmap[p[:3]]) if p[3] and where(x, y, p) else p for x, p in enumerate(r)] for y, r in enumerate(px)]


def bottle(z, ramp):
    """The vanilla honey bottle with the honey swapped for something else (cork and glass kept)."""
    honey = lambda x, y, p: y >= 5 and p[0] > p[2] + 80
    return ramp_recolor(vanilla(z, "item/honey_bottle"), ramp, honey)


def bat_soup(z):
    px = vanilla(z, "item/beetroot_soup")
    out = ramp_recolor(px, [0x2E1C14, 0x46301E, 0x5E422A], lambda x, y, p: p[0] > 2 * p[1])
    wing = {(10, 2): 0x2E221C, (11, 2): 0x2E221C, (9, 3): 0x2E221C, (10, 3): 0x6A4E40, (11, 3): 0x6A4E40, (12, 3): 0x2E221C,
            (9, 4): 0x6A4E40, (10, 4): 0x6A4E40, (11, 4): 0x2E221C, (13, 4): 0x2E221C, (8, 5): 0x6A4E40, (9, 5): 0x6A4E40,
            (12, 5): 0x6A4E40, (13, 5): 0x2E221C, (10, 5): 0x5A4030, (11, 5): 0x6A4E40}
    for (x, y), c in wing.items(): out[y][x] = rgb(c)
    return out


def glow(z, name, ramp):
    w, h, px = read_png((ITEM / f"{name}.png").read_bytes()) if (ITEM / f"{name}.png").exists() else (0, 0, None)
    return ramp_recolor([list(r) for r in px], ramp)


def vine(z, ripe):
    px = vanilla(z, "block/vine")
    out = ramp_recolor(px, [0x2C5A16, 0x3C7A1E, 0x4E9426, 0x62AC30, 0x7CC23E])
    berry = [0x7A1A18, 0xB8302A, 0xE0604A] if ripe else [0x3E6A1E, 0x7AA03A, 0xA8C860]
    for cx, cy in [(3, 3), (11, 2), (7, 7), (2, 11), (12, 10), (8, 13)]:
        for dx, dy, shade in [(0, 0, 1), (1, 0, 1), (0, 1, 0), (1, 1, 0), (1, -1, 2)][: 5 if ripe else 4]:
            x, y = cx + dx, cy + dy
            if 0 <= x < 16 and 0 <= y < 16: out[y][x] = rgb(berry[shade])
    return out


def main():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    SPRITES["mustard"] = bottle(z, [0x6E4A00, 0x9A6E06, 0xC09014, 0xD8AA22, 0xE8C440])
    SPRITES["oil"] = bottle(z, [0xA8A048, 0xC8C66C, 0xDEDE92, 0xEEF0B6, 0xFAFCDC])
    SPRITES["mayonnaise"] = bottle(z, [0xC8C0A0, 0xDCD6BA, 0xEEEAD4, 0xF8F6EA, 0xFFFFFA])
    SPRITES["bat_soup"] = bat_soup(z)
    SPRITES["mead"] = bottle(z, [0x9A6A10, 0xC8901E, 0xE4B036, 0xF4CC5A, 0xFFE68A])
    SPRITES["vinegar"] = bottle(z, [0x7A3A22, 0xA45A36, 0xC27C52, 0xD89C70, 0xEAC09A])
    SPRITES["mustard_seeds"] = ramp_recolor(vanilla(z, "item/wheat_seeds"), [0x6A4A10, 0x9A7418, 0xC89E2A, 0xE6C44A, 0xF4DA6A, 0xFFEC9A])
    SPRITES["cabbage_seeds"] = ramp_recolor(vanilla(z, "item/melon_seeds"), [0x1E1410, 0x3A2A20, 0x6A5444])
    SPRITES["raw_glow_squid"] = glow(z, "raw_squid", [0x0A2A2E, 0x0E3E44, 0x14585E, 0x1E7A7E, 0x3AA8A4, 0x7AE0D0, 0xC8FFF4])
    cal = glow(z, "calamari", [0x2EB8B0, 0xD0A868, 0xE4C088, 0xF2D8A6])  # calamari with a glowing teal rim and ink specks
    for y in range(16):
        for x in range(16):
            if cal[y][x][3] and (x * 3 + y * 5) % 4 == 0: cal[y][x] = rgb(0x6EF0DC if (x + y) % 3 else 0xC8FFF6)
    SPRITES["glow_calamari"] = cal
    SPRITES["block/peppercorn_vine"] = vine(z, False)
    SPRITES["block/peppercorn_vine_ripe"] = vine(z, True)
    files = []
    for name, px in SPRITES.items():
        dest = BLOCK / f"{name[6:]}.png" if name.startswith("block/") else SYN / f"{name[4:]}.png" if name.startswith("syn/") else SYN_BRIARS / f"{name[11:]}.png" if name.startswith("syn_briars/") else ITEM / f"{name}.png"
        write_png(dest, 16, 16, [[tuple(p) for p in r] for r in px])
        files.append(str(dest))
    print(f"wrote {len(files)} textures")
    if "--sheet" in sys.argv:
        out = sys.argv[sys.argv.index("--sheet") + 1]
        rows = []
        for i in range(0, len(files), 10):
            rows.append(files[i:i + 10])
        args = []
        for r in rows:
            args += ["(", *r, "-filter", "point", "-resize", "600%", "-background", "#8a8a8a", "-splice", "6x0", "+append", ")"]
        subprocess.run(["magick", *args, "-background", "#8a8a8a", "-splice", "0x6", "-append", "-alpha", "remove", "-alpha", "off", out], check=True)
        print("\n".join(f"{i:2d} {Path(f).stem}" for i, f in enumerate(files)))


if __name__ == "__main__":
    main()
