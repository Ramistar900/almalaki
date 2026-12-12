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

## Customer language

The customer interface supports Arabic, English, Turkish and French. Arabic remains the default. The selected language is stored locally under a SHA-256-derived customer account key, so a language choice on a shared device does not leak between customer accounts or overwrite owner settings.

- Customer settings exposes the language selector and applies changes immediately without restarting the app.
- Arabic uses right-to-left layout; English, Turkish and French use left-to-right layout.
- Customer navigation, linking, account and order flows, cart, checkout, reservation request form, appearance settings, and privacy/help copy use the localized customer text layer.
- Store names, product names, owner-authored menu text and news ticker content remain exactly as supplied by the store owner; the app does not translate tenant content behind the owner's back.
- The owner/admin interface remains separate from the customer's personal language preference.

## Database rollout

Migration `20261207010000_restaurant_appearance_settings.sql` adds the owner appearance JSON column. It reuses the canonical migration already present in the current main branch and is tested against the isolated local Supabase schema only. It has **not** been applied to production. Until it is applied with explicit approval, the app preserves existing logo/news publishing through a legacy-payload fallback and reports that shared appearance sync is pending.
