-- Oakspire override of openrune-central's copy (2.0.2).
-- WorldRepository.hasLoginWhitelistEntries(worldId) binds only the world id, but the original
-- query also expected an account name, so every login on a locked world failed with
-- "No reply from loginserver". isLoginWhitelisted uses its own inline query and is unaffected.
SELECT 1
FROM world_login_whitelist
WHERE world_id = ?
LIMIT 1
