const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_01";
const BOB_UID = "bob_other_02";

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

function nowPast(offsetMs = 1000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any shop collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Samsung Galaxy A16",
      category: "Smartphones",
      purchasePrice: 12000,
      sellingPrice: 14500,
      gstRate: 18,
      stockQty: 3,
      minStockAlert: 5,
      warrantyMonths: 12,
      updatedAtEpochMs: Date.now(),
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Rahul Das",
      phone: "9876543210",
      totalPurchases: 18500,
      totalPaid: 18500,
      pendingDues: 0,
      updatedAtEpochMs: Date.now(),
      createdAt: nowPast(5000),
      updatedAt: nowPast(5000),
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      name: "Hijacked",
      updatedAtEpochMs: Date.now(),
      updatedAt: nowPast(),
    })
  );
});

test("Owner can create and update shop_settings, products, imei_units, and stock_movements", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = nowPast(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("shop_settings").doc("default").set({
      userId: ALICE_UID,
      shopName: "AR Mobile Shop",
      tagline: "Smart Billing • Smart Business",
      address: "MG Road, Bengaluru",
      phone: "9876543210",
      invoicePrefix: "AR",
      nextInvoiceNumber: 1048,
      currencySymbol: "₹",
      defaultPaymentMethod: "Cash",
      gstEnabledByDefault: true,
      defaultGstRate: 18,
      defaultTemplateId: "classic_professional",
      gstTemplateId: "gst_professional",
      nonGstTemplateId: "modern_minimal",
      thermalTemplateId: "compact_thermal",
      templateConfig: {
        paperFormat: "A4",
        logoPlacement: "LEFT",
        accentColorHex: "#1565C0",
        showImei: true,
      },
      darkThemeMode: "SYSTEM",
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_a16").set({
      userId: ALICE_UID,
      name: "Samsung Galaxy A16",
      brand: "Samsung",
      model: "SM-A166B",
      category: "Smartphones",
      sku: "SAM-A16-128",
      barcode: "8806095123456",
      hsnCode: "85171300",
      purchasePrice: 12000,
      sellingPrice: 14500,
      gstRate: 18,
      stockQty: 3,
      minStockAlert: 5,
      warrantyMonths: 12,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_a16").update({
      stockQty: 10,
      updatedAtEpochMs: Date.now(),
      updatedAt: nowPast(500),
    })
  );

  // Reject ghost `id` field and tampered future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_bad").set({
      id: "prod_bad",
      userId: ALICE_UID,
      name: "Bad Product",
      category: "Smartphones",
      purchasePrice: 1000,
      sellingPrice: 1500,
      gstRate: 18,
      stockQty: 1,
      minStockAlert: 1,
      warrantyMonths: 12,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_future").set({
      userId: ALICE_UID,
      name: "Future Product",
      category: "Smartphones",
      purchasePrice: 1000,
      sellingPrice: 1500,
      gstRate: 18,
      stockQty: 1,
      minStockAlert: 1,
      warrantyMonths: 12,
      updatedAtEpochMs: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("imei_units").doc("imei_1").set({
      userId: ALICE_UID,
      productId: "prod_a16",
      productName: "Samsung Galaxy A16",
      imei1: "356938035643809",
      serialNumber: "R58W12345",
      status: "IN_STOCK",
      warrantyMonths: 12,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("stock_movements").doc("mov_1").set({
      userId: ALICE_UID,
      productId: "prod_a16",
      productName: "Samsung Galaxy A16",
      movementType: "STOCK_IN",
      quantityDelta: 10,
      unitPrice: 12000,
      timestampEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can create invoices, customers, payments, suppliers, purchases, expenses, and staff", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = nowPast(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Rahul Das",
      phone: "9876543210",
      totalPurchases: 18500,
      totalPaid: 18500,
      pendingDues: 0,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1047").set({
      userId: ALICE_UID,
      invoiceNumber: "#1047",
      customerId: "cust_1",
      customerName: "Rahul Das",
      customerPhone: "9876543210",
      gstBill: true,
      subtotal: 15677.97,
      itemDiscountTotal: 0,
      billDiscountAmount: 0,
      billDiscountPercent: 0,
      gstTotal: 2822.03,
      grandTotal: 18500,
      paidAmount: 18500,
      dueAmount: 0,
      paymentStatus: "PAID",
      paymentMethod: "UPI",
      templateId: "gst_professional",
      items: [
        {
          productId: "prod_a16",
          productName: "Samsung Galaxy A16",
          qty: 1,
          unitPrice: 15677.97,
          gstRate: 18,
          lineTotal: 18500,
        },
      ],
      invoiceDateEpochMs: Date.now(),
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation on invoice update
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1047").update({
      createdAt: nowPast(100),
      updatedAt: nowPast(100),
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("customer_payments").doc("pay_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerName: "Rahul Das",
      invoiceId: "inv_1047",
      amount: 5000,
      paymentMethod: "Cash",
      paidAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      name: "Ingram Micro India",
      phone: "9988776655",
      totalPurchased: 12500,
      totalPaid: 12500,
      outstandingBalance: 0,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("purchases").doc("pur_1").set({
      userId: ALICE_UID,
      purchaseNumber: "PUR-101",
      supplierId: "sup_1",
      supplierName: "Ingram Micro India",
      totalAmount: 12500,
      paidAmount: 12500,
      dueAmount: 0,
      paymentMethod: "Bank Transfer",
      purchaseType: "PURCHASE",
      items: [{ productId: "prod_a16", productName: "Samsung Galaxy A16", qty: 1, unitCost: 12500 }],
      purchaseDateEpochMs: Date.now(),
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Shop Electricity Bill",
      category: "Utilities",
      amount: 3200,
      paymentMethod: "UPI",
      expenseDateEpochMs: Date.now(),
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("staff_accounts").doc("staff_owner").set({
      userId: ALICE_UID,
      name: "Owner",
      role: "OWNER",
      pinHash: "1234",
      active: true,
      canCreateBill: true,
      canManageInventory: true,
      canManageCustomers: true,
      canViewReports: true,
      canManageSettings: true,
      updatedAtEpochMs: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );
});
