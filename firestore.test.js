const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied access to users, favorites, reservations, reviews, establishments, promotions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reservations").get());
  await assertFails(unauthDb.collection("reviews").where("establishmentId", "==", "est_local_1").get());
  await assertFails(unauthDb.collection("establishments").where("published", "==", true).get());
  await assertFails(unauthDb.collection("promotions").where("active", "==", true).get());
});

test("User profile & Empresa upgrade: owner creates personal profile, activates empresa, cannot self-assign admin role, cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Role escalation on create must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredRadiusKm: 10,
      favoriteCategories: ["Restaurantes"],
      notificationsReservations: true,
      notificationsPromotions: true,
      notificationsNews: true,
      role: "admin",
      accountType: "personal",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid personal create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Gourmet",
      email: "alice@example.com",
      city: "Bogota",
      preferredRadiusKm: 10,
      favoriteCategories: ["Restaurantes", "Cafeterías"],
      notificationsReservations: true,
      notificationsPromotions: true,
      notificationsNews: true,
      role: "user",
      accountType: "personal",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Upgrade to empresa succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "empresa",
      companyName: "Grupo Sabores Colombia SAS",
      companyNit: "900123456-7",
      companyDescription: "Restaurantes artesanales en Bogotá.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Role escalation on update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
});

test("Business (Empresa) establishments & promotions RBAC: personal blocked, empresa owns & manages own locals/promos, cannot spoof verified", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 3000);

  // Alice starts as personal, Bob is empresa
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Personal",
      email: "alice@example.com",
      preferredRadiusKm: 15,
      favoriteCategories: ["Restaurantes"],
      notificationsReservations: true,
      notificationsPromotions: true,
      notificationsNews: true,
      role: "user",
      accountType: "personal",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Empresario",
      email: "bob@example.com",
      preferredRadiusKm: 15,
      favoriteCategories: ["Cafeterías"],
      notificationsReservations: true,
      notificationsPromotions: true,
      notificationsNews: true,
      role: "user",
      accountType: "empresa",
      companyName: "Café Cordillera SAS",
      createdAt: now,
      updatedAt: now,
    })
  );

  const validEstPayload = (ownerId, verifiedFlag = false) => ({
    ownerId,
    companyName: "Café Cordillera SAS",
    name: "Café Cordillera Chapinero",
    description: "Café de origen colombiano y panadería artesanal.",
    category: "Cafeterías",
    cuisineType: "Café de especialidad",
    address: "Calle 67 # 7-20",
    neighborhood: "Chapinero",
    city: "Bogotá",
    latitude: 4.6533,
    longitude: -74.0586,
    phone: "+57 310 5551234",
    averagePriceCop: 28000,
    rating: 0.0,
    reviewCount: 0,
    supportsReservations: true,
    directIntegration: true,
    verifiedFlag,
    published: true,
    popularFlag: false,
    newFlag: true,
    coverImageUrl: "",
    schedule: [],
    menuItems: [
      {
        id: "dish_1",
        name: "Latte Huila",
        description: "Doble espresso con leche texturizada.",
        priceCop: 12000,
        category: "BEBIDAS",
        imageUrl: "",
        available: true,
      },
    ],
    tags: ["café", "chapinero"],
    createdAt: now,
    updatedAt: now,
  });

  // Personal user (Alice) CANNOT create establishment
  await assertFails(aliceDb.collection("establishments").doc("est_alice_1").set(validEstPayload(ALICE_UID, false)));

  // Empresa user (Bob) CANNOT spoof verifiedFlag = true
  await assertFails(bobDb.collection("establishments").doc("est_bob_1").set(validEstPayload(BOB_UID, true)));

  // Empresa user (Bob) CAN create his own establishment
  await assertSucceeds(bobDb.collection("establishments").doc("est_bob_1").set(validEstPayload(BOB_UID, false)));

  // Alice can query published establishments
  await assertSucceeds(aliceDb.collection("establishments").where("published", "==", true).get());

  // Bob can query all his owned establishments (including unpublished)
  await assertSucceeds(bobDb.collection("establishments").where("ownerId", "==", BOB_UID).get());

  // Bob can create a promotion for his own establishment
  await assertSucceeds(
    bobDb.collection("promotions").doc("promo_bob_1").set({
      ownerId: BOB_UID,
      establishmentId: "est_bob_1",
      establishmentName: "Café Cordillera Chapinero",
      title: "2x1 en Lattes",
      description: "Disfruta dos lattes de origen Huila por el precio de uno.",
      discountBadge: "2x1",
      validUntilLabel: "Hasta 31 Dic 2026",
      conditions: "Lunes a viernes de 14:00 a 17:00.",
      promoPriceCop: 12000,
      originalPriceCop: 24000,
      imageUrl: "",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot delete Bob's establishment or promotion
  await assertFails(aliceDb.collection("establishments").doc("est_bob_1").delete());
  await assertFails(aliceDb.collection("promotions").doc("promo_bob_1").delete());
});

test("Favorites privacy: owner manages favorites; other user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("est_bob_1").set({
      userId: ALICE_UID,
      establishmentId: "est_bob_1",
      establishmentName: "Café Cordillera",
      category: "Cafeterías",
      city: "Bogotá",
      rating: 4.8,
      coverImageUrl: "",
      createdAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("est_bob_1").delete());
});

test("Reservations state machine & Business owner management via collectionGroup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Customer (Alice) creates reservation targeting Bob's establishment
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reservations").doc("res_1").set({
      userId: ALICE_UID,
      establishmentId: "est_bob_1",
      establishmentOwnerId: BOB_UID,
      establishmentName: "Café Cordillera",
      establishmentPhone: "+57 310 5551234",
      dateLabel: "2026-12-20",
      timeLabel: "19:30",
      partySize: 2,
      notes: "Mesa tranquila",
      status: "PENDIENTE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot self-confirm
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reservations").doc("res_1").update({
      status: "CONFIRMADA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Business owner (Bob) CAN query incoming reservations via collectionGroup and confirm it
  await assertSucceeds(
    bobDb.collectionGroup("reservations").where("establishmentOwnerId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("reservations").doc("res_1").update({
      status: "CONFIRMADA",
      confirmationNote: "Mesa confirmada para las 19:30.",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin RBAC & Email Spoofing protection on establishments", async () => {
  const unverifiedSpoofDb = testEnv.authenticatedContext(BOB_UID, {
    email: "joanb7011@gmail.com",
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "joanb7011@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const estPayload = {
    ownerId: ADMIN_UID,
    name: "Casa San Isidro",
    description: "Cocina de autor con vista panoramica a Bogota.",
    category: "Restaurantes",
    cuisineType: "Alta cocina colombiana",
    address: "Cerro de Monserrate",
    neighborhood: "Monserrate",
    city: "Bogota",
    latitude: 4.6056,
    longitude: -74.0555,
    phone: "+57 601 2845700",
    averagePriceCop: 95000,
    rating: 4.9,
    reviewCount: 120,
    supportsReservations: true,
    directIntegration: true,
    verifiedFlag: true,
    published: true,
    popularFlag: true,
    newFlag: false,
    coverImageUrl: "",
    schedule: [],
    menuItems: [],
    tags: ["bogotá"],
    createdAt: now,
    updatedAt: now,
  };

  // Unverified spoofed admin email MUST fail
  await assertFails(unverifiedSpoofDb.collection("establishments").doc("est_san_isidro").set(estPayload));
  // Verified admin succeeds
  await assertSucceeds(verifiedAdminDb.collection("establishments").doc("est_san_isidro").set(estPayload));
});

test("App release OTA config (/app_config/release): signed-in read, non-admin & http URL denied, verified admin write allowed", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: "joanb7011@gmail.com",
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "joanb7011@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const validRelease = {
    latestVersionCode: 2,
    latestVersionName: "1.1.0",
    apkDownloadUrl: "https://github.com/kraken-industries/mundi-food/releases/download/v1.1.0/mundi-food.apk",
    releaseNotes: "Radar cercano mejorado y actualizaciones OTA desde la app.",
    forceUpdate: false,
    sha256Checksum: "a".repeat(64),
    publishedBy: ADMIN_UID,
    updatedAt: now,
  };

  // Unauthenticated cannot read
  await assertFails(unauthDb.collection("app_config").doc("release").get());
  // Non-admin and spoofed admin cannot write
  await assertFails(aliceDb.collection("app_config").doc("release").set(validRelease));
  await assertFails(spoofAdminDb.collection("app_config").doc("release").set(validRelease));
  // Insecure http:// URL MUST fail even for verified admin
  await assertFails(
    verifiedAdminDb.collection("app_config").doc("release").set({
      ...validRelease,
      apkDownloadUrl: "http://example.com/mundi-food.apk",
    })
  );
  // Invalid checksum length MUST fail
  await assertFails(
    verifiedAdminDb.collection("app_config").doc("release").set({
      ...validRelease,
      sha256Checksum: "1234",
    })
  );
  // Verified admin valid write succeeds
  await assertSucceeds(verifiedAdminDb.collection("app_config").doc("release").set(validRelease));
  // Signed-in regular user CAN read release doc
  await assertSucceeds(aliceDb.collection("app_config").doc("release").get());
  // Non-admin cannot delete release doc
  await assertFails(aliceDb.collection("app_config").doc("release").delete());
  // Verified admin can list? No, list is explicitly disabled
  await assertFails(aliceDb.collection("app_config").get());
});
