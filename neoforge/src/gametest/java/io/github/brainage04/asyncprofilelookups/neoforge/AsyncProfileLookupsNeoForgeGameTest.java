package io.github.brainage04.asyncprofilelookups.neoforge;

import io.github.brainage04.asyncprofilelookups.AsyncProfileLookups;
import io.github.brainage04.asyncprofilelookups.AsyncProfileLookupsGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Each test function needs a matching {@code data/<mod_id>/test_instance/<name>.json} in this
 * source set's resources.
 */
@EventBusSubscriber(modid = AsyncProfileLookups.MOD_ID)
public final class AsyncProfileLookupsNeoForgeGameTest {
    private AsyncProfileLookupsNeoForgeGameTest() {}

    @SubscribeEvent
    public static void registerTestFunctions(final RegisterEvent event) {
        register(
                event,
                "an_unknown_name_gets_the_offline_id_on_an_offline_server",
                AsyncProfileLookupsGameTests::anUnknownNameGetsTheOfflineIdOnAnOfflineServer);
        register(
                event,
                "an_unknown_name_is_refused_on_an_online_server",
                AsyncProfileLookupsGameTests::anUnknownNameIsRefusedOnAnOnlineServer);
        register(
                event,
                "a_second_lookup_in_the_same_second_is_refused",
                AsyncProfileLookupsGameTests::aSecondLookupInTheSameSecondIsRefused);
        register(
                event,
                "a_stale_answer_is_not_acted_on_and_the_retry_uses_the_cache",
                AsyncProfileLookupsGameTests::aStaleAnswerIsNotActedOnAndTheRetryUsesTheCache);
        register(
                event,
                "an_integrated_server_keeps_the_tree_it_had",
                AsyncProfileLookupsGameTests::anIntegratedServerKeepsTheTreeItHad);
        register(
                event,
                "a_slow_lookup_does_not_hold_the_server_thread",
                AsyncProfileLookupsGameTests::aSlowLookupDoesNotHoldTheServerThread);
        register(
                event,
                "an_uncached_name_is_opped_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsOppedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_opped_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsOppedWithoutALookup);
        register(
                event,
                "a_name_mojang_does_not_know_is_not_opped",
                AsyncProfileLookupsGameTests::aNameMojangDoesNotKnowIsNotOpped);
        register(
                event,
                "an_uncached_name_is_deopped_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsDeoppedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_deopped_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsDeoppedWithoutALookup);
        register(
                event,
                "an_uncached_name_is_banned_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsBannedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_banned_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsBannedWithoutALookup);
        register(
                event,
                "a_name_mojang_does_not_know_is_not_banned",
                AsyncProfileLookupsGameTests::aNameMojangDoesNotKnowIsNotBanned);
        register(
                event,
                "an_uncached_name_is_pardoned_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsPardonedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_pardoned_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsPardonedWithoutALookup);
        register(
                event,
                "an_uncached_name_is_whitelisted_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsWhitelistedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_whitelisted_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsWhitelistedWithoutALookup);
        register(
                event,
                "a_name_mojang_does_not_know_is_not_whitelisted",
                AsyncProfileLookupsGameTests::aNameMojangDoesNotKnowIsNotWhitelisted);
        register(
                event,
                "a_failed_lookup_is_refused_on_an_online_server",
                AsyncProfileLookupsGameTests::aFailedLookupIsRefusedOnAnOnlineServer);
        register(
                event,
                "a_failed_lookup_gets_the_offline_id_on_an_offline_server",
                AsyncProfileLookupsGameTests::aFailedLookupGetsTheOfflineIdOnAnOfflineServer);
        register(
                event,
                "a_lookup_refused_by_the_server_limit_changes_nothing",
                AsyncProfileLookupsGameTests::aLookupRefusedByTheServerLimitChangesNothing);
        register(
                event,
                "a_command_run_through_the_server_applies_the_answer",
                AsyncProfileLookupsGameTests::aCommandRunThroughTheServerAppliesTheAnswer);
        register(
                event,
                "a_selector_never_reaches_the_lookup",
                AsyncProfileLookupsGameTests::aSelectorNeverReachesTheLookup);
        register(
                event,
                "a_name_that_cannot_be_an_account_is_answered_as_vanilla_does",
                AsyncProfileLookupsGameTests::aNameThatCannotBeAnAccountIsAnsweredAsVanillaDoes);
        register(
                event,
                "an_uncached_name_is_unlisted_once_the_lookup_answers",
                AsyncProfileLookupsGameTests::anUncachedNameIsUnlistedOnceTheLookupAnswers);
        register(
                event,
                "a_known_name_is_unlisted_without_a_lookup",
                AsyncProfileLookupsGameTests::aKnownNameIsUnlistedWithoutALookup);
        register(
                event,
                "the_servers_own_cache_answers_only_valid_names",
                AsyncProfileLookupsGameTests::theServersOwnCacheAnswersOnlyValidNames);
        register(
                event,
                "the_servers_own_cache_drops_an_expired_name_like_vanilla",
                AsyncProfileLookupsGameTests::theServersOwnCacheDropsAnExpiredNameLikeVanilla);
    }

    private static void register(
            final RegisterEvent event,
            final String name,
            final java.util.function.Consumer<net.minecraft.gametest.framework.GameTestHelper>
                    test) {
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                Identifier.fromNamespaceAndPath(AsyncProfileLookups.MOD_ID, name),
                () -> test);
    }
}
