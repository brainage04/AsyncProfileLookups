package io.github.brainage04.asyncprofilelookups;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class AsyncProfileLookupsGameTest {
    @GameTest
    public void anIntegratedServerKeepsTheTreeItHad(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anIntegratedServerKeepsTheTreeItHad(context);
    }

    // The lookup sleeps 1 s and the test joins its thread, so the default 20 ticks is too few.
    @GameTest(maxTicks = 60)
    public void aSlowLookupDoesNotHoldTheServerThread(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aSlowLookupDoesNotHoldTheServerThread(context);
    }

    @GameTest
    public void anUncachedNameIsOppedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsOppedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsOppedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsOppedWithoutALookup(context);
    }

    @GameTest
    public void aNameMojangDoesNotKnowIsNotOpped(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aNameMojangDoesNotKnowIsNotOpped(context);
    }

    @GameTest
    public void anUncachedNameIsDeoppedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsDeoppedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsDeoppedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsDeoppedWithoutALookup(context);
    }

    @GameTest
    public void anUncachedNameIsBannedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsBannedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsBannedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsBannedWithoutALookup(context);
    }

    @GameTest
    public void aNameMojangDoesNotKnowIsNotBanned(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aNameMojangDoesNotKnowIsNotBanned(context);
    }

    @GameTest
    public void anUncachedNameIsPardonedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsPardonedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsPardonedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsPardonedWithoutALookup(context);
    }

    @GameTest
    public void anUncachedNameIsWhitelistedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsWhitelistedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsWhitelistedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsWhitelistedWithoutALookup(context);
    }

    @GameTest
    public void aNameMojangDoesNotKnowIsNotWhitelisted(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aNameMojangDoesNotKnowIsNotWhitelisted(context);
    }

    @GameTest
    public void anUncachedNameIsUnlistedOnceTheLookupAnswers(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUncachedNameIsUnlistedOnceTheLookupAnswers(context);
    }

    @GameTest
    public void aKnownNameIsUnlistedWithoutALookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aKnownNameIsUnlistedWithoutALookup(context);
    }

    @GameTest
    public void anUnknownNameGetsTheOfflineIdOnAnOfflineServer(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUnknownNameGetsTheOfflineIdOnAnOfflineServer(context);
    }

    @GameTest
    public void anUnknownNameIsRefusedOnAnOnlineServer(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.anUnknownNameIsRefusedOnAnOnlineServer(context);
    }

    @GameTest
    public void aSecondLookupInTheSameSecondIsRefused(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aSecondLookupInTheSameSecondIsRefused(context);
    }

    @GameTest
    public void aStaleAnswerIsNotActedOnAndTheRetryUsesTheCache(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aStaleAnswerIsNotActedOnAndTheRetryUsesTheCache(context);
    }

    @GameTest
    public void aFailedLookupIsRefusedOnAnOnlineServer(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aFailedLookupIsRefusedOnAnOnlineServer(context);
    }

    @GameTest
    public void aFailedLookupGetsTheOfflineIdOnAnOfflineServer(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aFailedLookupGetsTheOfflineIdOnAnOfflineServer(context);
    }

    @GameTest
    public void aLookupRefusedByTheServerLimitChangesNothing(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aLookupRefusedByTheServerLimitChangesNothing(context);
    }

    @GameTest
    public void aCommandRunThroughTheServerAppliesTheAnswer(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aCommandRunThroughTheServerAppliesTheAnswer(context);
    }

    @GameTest
    public void aSelectorNeverReachesTheLookup(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aSelectorNeverReachesTheLookup(context);
    }

    @GameTest
    public void aNameThatCannotBeAnAccountIsAnsweredAsVanillaDoes(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.aNameThatCannotBeAnAccountIsAnsweredAsVanillaDoes(context);
    }

    @GameTest
    public void theServersOwnCacheAnswersOnlyValidNames(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.theServersOwnCacheAnswersOnlyValidNames(context);
    }

    @GameTest
    public void theServersOwnCacheDropsAnExpiredNameLikeVanilla(final GameTestHelper context) {
        AsyncProfileLookupsGameTests.theServersOwnCacheDropsAnExpiredNameLikeVanilla(context);
    }
}
