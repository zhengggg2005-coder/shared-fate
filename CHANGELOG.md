# Changelog

## 1.1.1 – Team elimination / 团灭机制

- Ordinary lethal damage to the final standing member now immediately kills every downed teammate, with just one shared-inventory reset. A solo participant has no possible rescuer and dies immediately.
- Nonparticipants remain unaffected. Ordinary individual revival, timeout, and give-up rules remain unchanged.
- Isolated GameTest now exercises a three-player wipe and checks its single shared reset.

## 1.1.0 – Downed teammate rescue / 倒地救援

- Added a 60-second (1,200 server tick) incapacitation window for ordinary lethal hits.
- Vanilla crawling pose and glowing outline mark downed players; movement and inventory interactions are restricted.
- Living teammates can revive by continuously sneaking in line of sight within 2.5 blocks for 5 seconds. Action bar progress, reset on interruption.
- Revive preserves shared items and restores two hearts. True death on timer expiry or `/sharedfate giveup` invokes the existing shared inventory reset.
- Handles duplicate death, disconnect/unfinished server restart recovery, and prevents disabling during a rescue.
- Added Chinese/English rescue messages and separate Fabric GameTest source.

## 1.0.0 – initial release

- Host-side shared 36 inventory/hotbar slots for survival and adventure.
- Independent health, hunger, armor, offhand and ender chests.
- True death resets shared inventory, not teammates' lives or persistent containers.
- Persistent world inventory data, late joiner protection, and opt-in administrative controls.
