# Customer interface appearance

This feature belongs to the Almalaki store app only. It does not change ROYAL TV.

## Ownership boundaries

- Owner appearance is shared by customers linked to one store. It is stored in the existing `restaurant_interface_settings.appearance_settings` JSON column and is keyed by `restaurant_id`.
- Owner background files are uploaded beneath `<restaurant UUID>/backgrounds/` in the existing `product-images` bucket. Existing tenant-folder Storage policies enforce owner scope.
- Customer appearance overrides are stored locally in private app storage and SharedPreferences under a SHA-256-derived customer account key. They are never written to the owner's shared settings.
- Resetting customer appearance clears personal overrides so the store defaults apply again.

## Supported appearance controls

Customer personal controls:
- Built-in image presets and a selected image from the device gallery.
- Personal accent palette, overlay, image fit and image position.
- Arabic/English font selection saved per customer account.

Store owner controls:
- Built-in image presets and a selected background from the owner's gallery.
- Background preview, overlay, image fit and image position.
- Shared button/accent color, product-card corner radius and card entrance effect.
- Editable customer menu title and subtitle.
- Existing store logo and news-text settings remain supported.

The current built-in image choices reuse existing drawable image assets. The customer and owner can also select their own gallery images. A larger curated photographic pack can be added as separate assets later.

## Language limitation

The current app has no complete localized string catalog; most customer-facing UI copy is hard-coded in Arabic. The feature therefore keeps the existing language rather than showing an English switch that would only translate part of the app. Full language selection requires a complete translation catalog and UI coverage.

## Database rollout

Migration `20261206050000_store_interface_appearance.sql` adds the owner appearance JSON column. It is included in this branch and tested against the isolated local Supabase schema only. It has **not** been applied to production. Until it is applied with explicit approval, the app preserves existing logo/news publishing through a legacy-payload fallback and reports that shared appearance sync is pending.
