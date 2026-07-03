# Fuji.exe.c — Call Graph Analysis

> [!NOTE]
> This is a **Ghidra-decompiled** 16-bit DOS binary (persuade-code, not native C). All functions carry the `__cdecl16near` or `__cdecl16far` calling convention. Names like `FUN_XXXX_YYYY` encode the **segment:offset** address from the original executable.

---

## Entry Points

| Function | Line | Convention | Role |
|---|---|---|---|
| `FUN_3cce_000d` | 26400 | `__cdecl16far` | **True Entry Point** — sets up segment tables, installs interrupt vectors (calls `FUN_3cce_003b`), then jumps to the two main runtime segments |
| `FUN_3cce_0000` | 26391 | `__cdecl16near` | Near-call stub that calls `FUN_3d31_0116` (DS-segment init) |
| `FUN_1000_05da` | 61 | `__cdecl16near` | Large game-data initializer — loads screen tile maps, stat tables, and AI movement tables via `FUN_3d31_0bb6` |

> [!IMPORTANT]
> `FUN_3cce_000d` is the **binary entry point** — it is a `__cdecl16far` function (cross-segment), consistent with an MS-DOS `.exe` startup stub. It wires up the ISR (Interrupt Service Routine) table before handing control to the main logic in `FUN_3cce_014e` and the game loop via `FUN_3d31_0627`.

---

## Full Call Graph

```mermaid
flowchart TD
    %% ── ENTRY POINTS ─────────────────────────────────────────
    EP["FUN_3cce_000d\n(far ENTRY POINT)"]:::entry
    EP --> F3b["FUN_3cce_003b\n(ISR installer)"]
    EP --> F033c["FUN_3cce_033c\n(ext)"]:::external
    EP --> F0364["FUN_3d31_0364\n(ext)"]:::external
    EP --> F0369["FUN_3d31_0369\n(ext)"]:::external

    STUB["FUN_3cce_0000\n(near stub)"]:::entry
    STUB --> F0116["FUN_3d31_0116\n(ext)"]:::external

    INIT["FUN_1000_05da\n(data initializer)"]:::entry
    INIT --> F02cd["FUN_3d31_02cd\n(ext)"]:::external
    INIT --> F0701["FUN_3d31_0701\n(ext)"]:::external
    INIT --> F05fe["FUN_3d31_05fe\n(ext)"]:::external
    INIT --> F0291["FUN_3d31_0291\n(ext)"]:::external
    INIT --> F08b1["FUN_3d31_08b1\n(ext)"]:::external
    INIT --> F08ec["FUN_3d31_08ec\n(ext)"]:::external
    INIT --> F09a1["FUN_3d31_09a1\n(ext)"]:::external
    INIT --> F096d["FUN_3d31_096d\n(ext)"]:::external
    INIT --> F0bb6["FUN_3d31_0bb6\n(ext)"]:::external

    %% ── SEGMENT 3cce — Game UI / Input layer ─────────────────
    subgraph seg3cce ["Segment 3cce — UI / Input / Control"]
        F3b --> Fa3["FUN_3cce_00a3\n(input handler A)"]
        F3b --> Ff0["FUN_3cce_00f0\n(input handler B)"]
        F3b --> F2c6["FUN_3cce_02c6\n(main loop)"]
        F3b --> F0614["FUN_3cce_0614\n(render/output)"]

        F014e["FUN_3cce_014e\n(kbd flush / reset)"]
        F014e --> F0489["FUN_3cce_0489\n(timer reset)"]
        F014e --> F0482["FUN_3cce_0482\n(ext)"]:::external
        F014e --> STUB

        F2c6 --> F014e
        F2c6 --> F031a["FUN_3cce_031a\n(ext)"]:::external
        F2c6 --> F033c
        F2c6 --> F039f["FUN_3cce_039f\n(ext)"]:::external
        F2c6 --> F0482
        F2c6 --> F0489
        F2c6 --> F04e2["FUN_3cce_04e2\n(timer tick)"]
        F2c6 --> thunkF["thunk_FUN_3cce_0614"]

        Fa3 --> F0614
        Ff0 --> F0614

        F0489 --> F04e2
        F0489 --> F0614
        F0489 --> thunkF

        F04e2 --> F0614

        thunkF --> F0614

        F0614 --> F0620["FUN_3cce_0620\n(ext)"]:::external
        F0614 --> F3d00["FUN_3d31_0000\n(ext)"]:::external
        F0614 --> F00b1["FUN_3d31_00b1\n(font/text init)"]
        F0614 --> F02cd
        F0614 --> F02e6["FUN_3d31_02e6\n(ext)"]:::external
        F0614 --> F0364
        F0614 --> F0369
        F0614 --> F1d1d["FUN_3d31_1d1d\n(cleanup)"]
    end

    %% ── SEGMENT 3d31 — Core engine ───────────────────────────
    subgraph seg3d31 ["Segment 3d31 — Core Engine"]
        F00b1 --> F010f["FUN_3d31_010f\n(ext)"]:::external
        F00b1 --> F0116
        F00b1 --> F01f0["FUN_3d31_01f0\n(font load A)"]
        F00b1 --> F01fe["FUN_3d31_01fe\n(font load B)"]
        F00b1 --> F0218["FUN_3d31_0218\n(ext)"]:::external
        F00b1 --> F0232["FUN_3d31_0232\n(mem setup)"]
        F00b1 --> F03be["FUN_3d31_03be\n(ext)"]:::external

        F01f0 --> F0232
        F01fe --> F020a["FUN_3d31_020a\n(font measure)"]
        F01fe --> F0232
        F020a --> F0218
        F020a --> F021f["FUN_3d31_021f\n(ext)"]:::external
        F020a --> F022a["FUN_3d31_022a\n(ext)"]:::external
        F020a --> F0232

        F0232 --> F010f
        F0232 --> F0291
        F0232 --> F02cd
        F0232 --> F02e6
        F0232 --> F0364
        F0232 --> F0369
        F0232 --> F0371["FUN_3d31_0371\n(ext)"]:::external
        F0232 --> F03be
        F0232 --> F03fa["FUN_3d31_03fa\n(seg setup)"]

        %% Game loop
        F0627["FUN_3d31_0627\n(GAME LOOP)"]:::gameloop
        F0627 --> F0499["FUN_3d31_0499\n(loop tick A)"]
        F0627 --> F04f7["FUN_3d31_04f7\n(loop tick B)"]
        F0627 --> F0546["FUN_3d31_0546\n(sprite update)"]
        F0627 --> F0619["FUN_3d31_0619\n(ext)"]:::external
        F0627 --> F0635["FUN_3d31_0635\n(ext)"]:::external
        F0627 --> F067b["FUN_3d31_067b\n(ext)"]:::external
        F0627 --> F06c6["FUN_3d31_06c6\n(ext)"]:::external
        F0627 --> F0701
        F0627 --> F072d["FUN_3d31_072d\n(ext)"]:::external
        F0627 --> F0789["FUN_3d31_0789\n(ext)"]:::external
        F0627 --> F07bd["FUN_3d31_07bd\n(ext)"]:::external
        F0627 --> F081b["FUN_3d31_081b\n(ext)"]:::external
        F0627 --> F0875["FUN_3d31_0875\n(ext)"]:::external
        F0627 --> F08b1
        F0627 --> F08ec
        F0627 --> F096d
        F0627 --> F0992["FUN_3d31_0992\n(AI/event engine)"]
        F0627 --> Fce["FUN_3d31_17ce\n(save state)"]
        F0627 --> F18b1["FUN_3d31_18b1\n(menu handler)"]

        F0499 --> F0619
        F04f7 --> F0619
        F0546 --> F0499
        F0546 --> F059d["FUN_3d31_059d\n(ext)"]:::external
        F0546 --> F05dd["FUN_3d31_05dd\n(ext)"]:::external
        F0546 --> F05fe
        F0546 --> F0619
        F0546 --> F0627

        %% AI / Event engine
        F0992 --> F010f
        F0992 --> F09a1
        F0992 --> F09a8["FUN_3d31_09a8\n(ext)"]:::external
        F0992 --> F0a3f["FUN_3d31_0a3f\n(ext)"]:::external
        F0992 --> F0a6f["FUN_3d31_0a6f\n(ext)"]:::external
        F0992 --> F0a87["FUN_3d31_0a87\n(ext)"]:::external
        F0992 --> F0ac4["FUN_3d31_0ac4\n(ext)"]:::external
        F0992 --> F0b9c["FUN_3d31_0b9c\n(ext)"]:::external
        F0992 --> F0bb6
        F0992 --> F0bda["FUN_3d31_0bda\n(ext)"]:::external
        F0992 --> F0c1b["FUN_3d31_0c1b\n(ext)"]:::external
        F0992 --> F0c47["FUN_3d31_0c47\n(ext)"]:::external
        F0992 --> F0c8d["FUN_3d31_0c8d\n(ext)"]:::external
        F0992 --> F0cb8["FUN_3d31_0cb8\n(ext)"]:::external
        F0992 --> F0ce5["FUN_3d31_0ce5\n(ext)"]:::external
        F0992 --> F0d44["FUN_3d31_0d44\n(ext)"]:::external
        F0992 --> F0ddd["FUN_3d31_0ddd\n(ext)"]:::external
        F0992 --> F0e14["FUN_3d31_0e14\n(ext)"]:::external
        F0992 --> F0e68["FUN_3d31_0e68\n(ext)"]:::external
        F0992 --> F0ffa["FUN_3d31_0ffa\n(ext)"]:::external
        F0992 --> F11bd["FUN_3d31_11bd\n(video blit)"]

        %% Video / Font subsystem
        F0ffe["FUN_3d31_0ffe\n(draw char)"] --> F11bd
        F10c1["FUN_3d31_10c1\n(draw string)"] --> F11bd

        %% Script/data subsystem
        F12a1["FUN_3d31_12a1\n(script parser)"]
        F12a1 --> F010f
        F12a1 --> F0ffa
        F12a1 --> F0ffe
        F12a1 --> F10c1
        F12a1 --> F11c4["FUN_3d31_11c4\n(ext)"]:::external
        F12a1 --> F123b["FUN_3d31_123b\n(int-to-str)"]
        F12a1 --> F1265["FUN_3d31_1265\n(str copy)"]
        F12a1 --> F130f["FUN_3d31_130f\n(ext)"]:::external
        F12a1 --> F1315["FUN_3d31_1315\n(ext)"]:::external
        F12a1 --> F131b["FUN_3d31_131b\n(ext)"]:::external
        F12a1 --> F1321["FUN_3d31_1321\n(ext)"]:::external
        F12a1 --> F1327["FUN_3d31_1327\n(ext)"]:::external
        F12a1 --> F1331["FUN_3d31_1331\n(ext)"]:::external
        F12a1 --> F1335["FUN_3d31_1335\n(ext)"]:::external
        F12a1 --> F1339["FUN_3d31_1339\n(ext)"]:::external
        F12a1 --> F1341["FUN_3d31_1341\n(ext)"]:::external

        F123b --> F1252["FUN_3d31_1252\n(str helper)"]

        F135b["FUN_3d31_135b"] --> F0ffe
        F1365["FUN_3d31_1365"] --> F0ffa
        F136f["FUN_3d31_136f"] --> F10c1

        %% Full script runner
        F1379["FUN_3d31_1379\n(full script runner)"]
        F1379 --> F010f
        F1379 --> F0ffa
        F1379 --> F0ffe
        F1379 --> F10c1
        F1379 --> F11c4
        F1379 --> F123b
        F1379 --> F1265
        F1379 --> F12a1
        F1379 --> F135b
        F1379 --> F1365
        F1379 --> F136f
        F1379 --> F1383["FUN_3d31_1383\n(ext)"]:::external
        F1379 --> F13d4["FUN_3d31_13d4\n(ext)"]:::external
        F1379 --> F13e8["FUN_3d31_13e8\n(ext)"]:::external
        F1379 --> F1447["FUN_3d31_1447\n(ext)"]:::external
        F1379 --> F14e5["FUN_3d31_14e5\n(ext)"]:::external
        F1379 --> F158e["FUN_3d31_158e\n(ext)"]:::external
        F1379 --> F1631["FUN_3d31_1631\n(ext)"]:::external
        F1379 --> F1760["FUN_3d31_1760\n(ext)"]:::external
        F1379 --> F1766["FUN_3d31_1766\n(ext)"]:::external
        F1379 --> F177f["FUN_3d31_177f\n(draw helpers)"]

        F177f --> F0ffe
        F177f --> F10c1

        %% Save / Menu
        Fce --> F17ea["FUN_3d31_17ea\n(save write)"]

        F18b1 --> F199d["FUN_3d31_199d\n(char read)"]
        F18b1 --> F19a9["FUN_3d31_19a9\n(menu process)"]

        F19a9 --> F1b1e["FUN_3d31_1b1e\n(menu render)"]
        F19a9 --> F1baa["FUN_3d31_1baa\n(game state mgr)"]

        %% Game state manager
        F1baa --> Fce
        F1baa --> F180a["FUN_3d31_180a\n(ext)"]:::external
        F1baa --> F18b1
        F1baa --> F1a34["FUN_3d31_1a34\n(state transition)"]
        F1baa --> F1bf8["FUN_3d31_1bf8\n(ext)"]:::external
        F1baa --> F1c43["FUN_3d31_1c43\n(ext)"]:::external
        F1baa --> F1c74["FUN_3d31_1c74\n(ext)"]:::external
        F1baa --> F1cd7["FUN_3d31_1cd7\n(ext)"]:::external
        F1baa --> F1d0a["FUN_3d31_1d0a\n(ext)"]:::external

        F1a34 --> F180a
        F1a34 --> F1ae0["FUN_3d31_1ae0\n(load state)"]
        F1a34 --> F1b1e

        F1ae0 --> F0ffe
        F1ae0 --> F1265
        F1ae0 --> F1baa

        F1b1e --> F10c1
        F1b1e --> F11c4
        F1b1e --> F1baa

        %% Cleanup
        F1d1d["FUN_3d31_1d1d\n(exit/cleanup)"]
    end

    %% ── SEGMENT 30cc — secondary handlers ────────────────────
    subgraph seg30cc ["Segment 30cc — Secondary Handlers"]
        F30cc1["FUN_30cc_0637\n(handler A)"]
        F30cc2["FUN_30cc_0948\n(handler B)"]
    end

    %% Cross-segment wiring
    EP --> F014e
    F0614 --> F0627

    %% Styles
    classDef entry fill:#f59e0b,stroke:#b45309,color:#000,font-weight:bold
    classDef gameloop fill:#3b82f6,stroke:#1d4ed8,color:#fff,font-weight:bold
    classDef external fill:#374151,stroke:#6b7280,color:#9ca3af,font-style:italic
    classDef default fill:#1e293b,stroke:#475569,color:#e2e8f0
```

---

## Defined Functions Summary

| Address | Name | Role |
|---|---|---|
| `1000:05da` | `FUN_1000_05da` | Data initializer — loads tile/stat/AI tables |
| `1000:26c4` | `FUN_1000_26c4` | Secondary data init |
| `30cc:0637` | `FUN_30cc_0637` | Secondary handler A |
| `30cc:0948` | `FUN_30cc_0948` | Secondary handler B |
| `3cce:0000` | `FUN_3cce_0000` | Near stub — DS init |
| `3cce:003b` | `FUN_3cce_003b` | ISR installer — sets up interrupt handlers |
| `3cce:00a3` | `FUN_3cce_00a3` | Input handler A |
| `3cce:00f0` | `FUN_3cce_00f0` | Input handler B |
| `3cce:014e` | `FUN_3cce_014e` | Keyboard flush / soft reset |
| `3cce:02c6` | `FUN_3cce_02c6` | Main event/input loop |
| `3cce:0489` | `FUN_3cce_0489` | Timer reset |
| `3cce:04e2` | `FUN_3cce_04e2` | Timer tick |
| `3cce:0614` | `FUN_3cce_0614` | Render / output dispatch |
| `3d31:00b1` | `FUN_3d31_00b1` | Font/text subsystem init |
| `3d31:01f0` | `FUN_3d31_01f0` | Font load A |
| `3d31:01fe` | `FUN_3d31_01fe` | Font load B |
| `3d31:020a` | `FUN_3d31_020a` | Font measure |
| `3d31:0232` | `FUN_3d31_0232` | Memory/segment setup |
| `3d31:03fa` | `FUN_3d31_03fa` | Segment setup helper |
| `3d31:0499` | `FUN_3d31_0499` | Loop tick A |
| `3d31:04f7` | `FUN_3d31_04f7` | Loop tick B |
| `3d31:0546` | `FUN_3d31_0546` | Sprite/entity update |
| `3d31:0619` | `FUN_3d31_0619` | (ext) render primitive |
| `3d31:0627` | `FUN_3d31_0627` | **Game loop** — top-level dispatcher |
| `3d31:0992` | `FUN_3d31_0992` | AI / event engine |
| `3d31:0ffe` | `FUN_3d31_0ffe` | Draw character |
| `3d31:10c1` | `FUN_3d31_10c1` | Draw string |
| `3d31:11bd` | `FUN_3d31_11bd` | Video blit |
| `3d31:11c4` | `FUN_3d31_11c4` | (ext) |
| `3d31:123b` | `FUN_3d31_123b` | Int-to-string |
| `3d31:1252` | `FUN_3d31_1252` | String helper |
| `3d31:1265` | `FUN_3d31_1265` | String copy |
| `3d31:12a1` | `FUN_3d31_12a1` | Script parser |
| `3d31:135b` | `FUN_3d31_135b` | Draw char wrapper |
| `3d31:1365` | `FUN_3d31_1365` | Draw wrapper |
| `3d31:136f` | `FUN_3d31_136f` | Draw string wrapper |
| `3d31:1379` | `FUN_3d31_1379` | Full script runner |
| `3d31:177f` | `FUN_3d31_177f` | Draw helpers |
| `3d31:17ce` | `FUN_3d31_17ce` | Save state |
| `3d31:17ea` | `FUN_3d31_17ea` | Save write |
| `3d31:180a` | `FUN_3d31_180a` | (ext) |
| `3d31:18b1` | `FUN_3d31_18b1` | Menu handler |
| `3d31:199d` | `FUN_3d31_199d` | Character read |
| `3d31:19a9` | `FUN_3d31_19a9` | Menu process |
| `3d31:1a34` | `FUN_3d31_1a34` | State transition |
| `3d31:1ae0` | `FUN_3d31_1ae0` | Load state |
| `3d31:1b1e` | `FUN_3d31_1b1e` | Menu render |
| `3d31:1baa` | `FUN_3d31_1baa` | Game state manager |
| `3d31:1d1d` | `FUN_3d31_1d1d` | Exit / cleanup |

> [!TIP]
> 211 additional functions are **called but not defined** in this file — they live in other segments of the original binary (segments `1301`, `196b`, `2364`, `29e3`, `361e`, `3cc6`, etc.).
