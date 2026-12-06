\set ON_ERROR_STOP on

BEGIN;

DO $$
DECLARE
    test_restaurant_id uuid;
    stored_settings jsonb;
BEGIN
    INSERT INTO public.restaurants (name, status)
    VALUES ('appearance-settings-test', 'active')
    RETURNING id INTO test_restaurant_id;

    INSERT INTO public.restaurant_interface_settings (restaurant_id)
    VALUES (test_restaurant_id)
    RETURNING appearance_settings INTO stored_settings;

    IF stored_settings <> '{}'::jsonb THEN
        RAISE EXCEPTION 'appearance_settings default must be an empty JSON object, got %', stored_settings;
    END IF;

    BEGIN
        INSERT INTO public.restaurant_interface_settings (restaurant_id, appearance_settings)
        VALUES (gen_random_uuid(), '[]'::jsonb);
        RAISE EXCEPTION 'appearance_settings accepted a non-object JSON value';
    EXCEPTION
        WHEN check_violation THEN
            NULL;
        WHEN foreign_key_violation THEN
            -- The FK may be checked before the JSON shape constraint on some plans.
            -- Re-run against a valid restaurant row to prove the JSON constraint.
            BEGIN
                INSERT INTO public.restaurant_interface_settings (restaurant_id, appearance_settings)
                VALUES (test_restaurant_id, '[]'::jsonb);
                RAISE EXCEPTION 'appearance_settings accepted a non-object JSON value';
            EXCEPTION
                WHEN check_violation THEN NULL;
            END;
    END;
END
$$;

ROLLBACK;
