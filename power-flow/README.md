# Native Power Flow

Development preview. Requires KS 2026.12.10+. Configure sensors in the native card editor. Power inputs in W or kW. Battery positive = discharge by default; invert if necessary. Both PV sensors must represent independent generation. House consumption includes EV and heat pump. Optional consumers appear above the configured threshold. No code or HA write actions. Build from root: `python3 tools/build.py power-flow --android-platform 35`. Runtime rendering and more-info actions need device testing.
