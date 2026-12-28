const test = require("node:test");
const assert = require("node:assert/strict");
const {
  computeAdWatchState,
  ADS_MAX_UNLOCKS,
  ADS_PER_UNLOCK,
} = require("../lib/ad-watch.js");

const NOW = 1_700_000_000_000;
const CYCLE_MS = 30 * 24 * 60 * 60 * 1000;

test("idempotencia: mismo requestId no duplica progreso ni escribe", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - 1000,
      adsWatchedProgress: 1,
      adEventsUnlocked: 0,
      lastAdWatchRequestId: "req-1",
    },
    NOW,
    "req-1"
  );
  assert.equal(res.shouldWrite, false);
  assert.deepEqual(res.response, {
    unlocked: false,
    progress: 1,
    capped: false,
    idempotent: true,
  });
});

test("primer anuncio en ciclo vigente avanza progreso 0 -> 1 sin desbloquear", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - 1000,
      adsWatchedProgress: 0,
      adEventsUnlocked: 0,
    },
    NOW,
    "req-2"
  );
  assert.equal(res.shouldWrite, true);
  assert.deepEqual(res.response, { unlocked: false, progress: 1, capped: false });
  assert.deepEqual(res.rootUpdates, {
    adEventsUnlocked: 0,
    adsWatchedProgress: 1,
    lastAdWatchRequestId: "req-2",
  });
  assert.deepEqual(res.privateUpdates, {
    adEventsUnlocked: 0,
    adsWatchedProgress: 1,
  });
  assert.equal("lastAdWatchRequestId" in res.privateUpdates, false);
});

test("segundo anuncio completa desbloqueo (progress -> 0, unlocked -> true)", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - 1000,
      adsWatchedProgress: ADS_PER_UNLOCK - 1,
      adEventsUnlocked: 0,
    },
    NOW,
    "req-3"
  );
  assert.equal(res.shouldWrite, true);
  assert.deepEqual(res.response, { unlocked: true, progress: 0, capped: false });
  assert.equal(res.rootUpdates.adEventsUnlocked, 1);
  assert.equal(res.privateUpdates.adEventsUnlocked, 1);
});

test("cap ADS_MAX_UNLOCKS rechaza nuevos anuncios sin escribir", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - 1000,
      adsWatchedProgress: 0,
      adEventsUnlocked: ADS_MAX_UNLOCKS,
    },
    NOW,
    "req-4"
  );
  assert.equal(res.shouldWrite, false);
  assert.deepEqual(res.response, {
    unlocked: false,
    progress: 0,
    capped: true,
    cappedReason: "MAX_UNLOCKS",
  });
});

test("reset de ciclo tras 30 dias reinicia contadores y avanza progreso a 1", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - CYCLE_MS - 1,
      eventsCreatedInCycle: 3,
      joinRequestsInCycle: 4,
      adsWatchedProgress: 1,
      adEventsUnlocked: ADS_MAX_UNLOCKS,
    },
    NOW,
    "req-5"
  );
  assert.equal(res.shouldWrite, true);
  assert.deepEqual(res.response, { unlocked: false, progress: 1, capped: false });
  assert.deepEqual(res.privateUpdates, {
    currentCycleStartDate: NOW,
    eventsCreatedInCycle: 0,
    joinRequestsInCycle: 0,
    adEventsUnlocked: 0,
    adsWatchedProgress: 1,
  });
  assert.equal(res.rootUpdates.currentCycleStartDate, NOW);
});

test("requestId null no agrega lastAdWatchRequestId", () => {
  const res = computeAdWatchState(
    {
      currentCycleStartDate: NOW - 1000,
      adsWatchedProgress: 0,
      adEventsUnlocked: 0,
    },
    NOW,
    null
  );
  assert.equal(res.shouldWrite, true);
  assert.equal("lastAdWatchRequestId" in res.rootUpdates, false);
});
