BEGIN;
-- AlterTable
ALTER TABLE "Attendance" ADD COLUMN     "localDay" TEXT;
-- Historical scans were stored as UTC timestamps without a time zone.
UPDATE "Attendance" SET "localDay" = to_char("scannedAt", 'YYYY-MM-DD');
ALTER TABLE "Attendance" ALTER COLUMN "localDay" SET NOT NULL;

-- AlterTable
ALTER TABLE "Gym" ADD COLUMN     "timeZone" TEXT NOT NULL DEFAULT 'UTC';

-- AlterTable
-- Reject out-of-range or sub-paise values instead of rounding a customer's balance.
ALTER TABLE "Membership" ADD CONSTRAINT "feePaise_exact" CHECK ("feeAmount"::numeric * 100 = trunc("feeAmount"::numeric * 100) AND "feeAmount" BETWEEN 0 AND 21474836.47);
ALTER TABLE "Membership" DROP CONSTRAINT "feePaise_exact";
ALTER TABLE "Membership" RENAME COLUMN "feeAmount" TO "feePaise";
ALTER TABLE "Membership" ALTER COLUMN "feePaise" TYPE INTEGER USING ("feePaise"::numeric * 100)::integer,
ADD CONSTRAINT "feePaise_nonnegative" CHECK ("feePaise" >= 0),
ADD COLUMN     "planId" TEXT;

-- AlterTable
-- Reject out-of-range or sub-paise values instead of rounding a customer's balance.
ALTER TABLE "MembershipPlan" ADD CONSTRAINT "pricePaise_exact" CHECK ("price"::numeric * 100 = trunc("price"::numeric * 100) AND "price" BETWEEN 0 AND 21474836.47);
ALTER TABLE "MembershipPlan" DROP CONSTRAINT "pricePaise_exact";
ALTER TABLE "MembershipPlan" RENAME COLUMN "price" TO "pricePaise";
ALTER TABLE "MembershipPlan" ALTER COLUMN "pricePaise" TYPE INTEGER USING ("pricePaise"::numeric * 100)::integer,
ADD CONSTRAINT "pricePaise_nonnegative" CHECK ("pricePaise" >= 0);

-- AlterTable
-- Reject out-of-range or sub-paise values instead of rounding a customer's balance.
ALTER TABLE "Payment" ADD CONSTRAINT "amountPaise_exact" CHECK ("amount"::numeric * 100 = trunc("amount"::numeric * 100) AND "amount" BETWEEN 0 AND 21474836.47);
ALTER TABLE "Payment" DROP CONSTRAINT "amountPaise_exact";
ALTER TABLE "Payment" RENAME COLUMN "amount" TO "amountPaise";
ALTER TABLE "Payment" ALTER COLUMN "amountPaise" TYPE INTEGER USING ("amountPaise"::numeric * 100)::integer,
ADD CONSTRAINT "amountPaise_nonnegative" CHECK ("amountPaise" >= 0),
ADD COLUMN     "durationDays" INTEGER,
ADD COLUMN     "grantedEnd" TIMESTAMP(3),
ADD COLUMN     "planId" TEXT,
ADD COLUMN     "previousEnd" TIMESTAMP(3);

-- AlterTable
ALTER TABLE "PrRecord" ADD COLUMN     "proofId" TEXT,
ALTER COLUMN "gymId" DROP NOT NULL,
ALTER COLUMN "videoUrl" SET DEFAULT 'none';

-- CreateTable
CREATE TABLE "Proof" (
    "id" TEXT NOT NULL,
    "authorId" TEXT NOT NULL,
    "bytes" BYTEA NOT NULL,
    "status" TEXT NOT NULL DEFAULT 'PENDING',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "reviewedAt" TIMESTAMP(3),

    CONSTRAINT "Proof_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "PaymentEvent" (
    "id" TEXT NOT NULL,
    "paymentId" TEXT NOT NULL,
    "kind" TEXT NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "PaymentEvent_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE INDEX "Proof_authorId_createdAt_idx" ON "Proof"("authorId", "createdAt");

-- CreateIndex
CREATE INDEX "Attendance_memberId_scannedAt_idx" ON "Attendance"("memberId", "scannedAt");

-- CreateIndex
CREATE INDEX "Attendance_gymId_scannedAt_idx" ON "Attendance"("gymId", "scannedAt");

-- CreateIndex
CREATE UNIQUE INDEX "Attendance_gymId_memberId_localDay_key" ON "Attendance"("gymId", "memberId", "localDay");

-- CreateIndex
CREATE INDEX "Gym_name_id_idx" ON "Gym"("name", "id");

-- CreateIndex
CREATE INDEX "Gym_lat_lng_idx" ON "Gym"("lat", "lng");

-- CreateIndex
CREATE INDEX "Membership_memberId_gymId_idx" ON "Membership"("memberId", "gymId");

-- CreateIndex
CREATE UNIQUE INDEX "PrRecord_proofId_key" ON "PrRecord"("proofId");

-- CreateIndex
CREATE INDEX "PrRecord_memberId_exerciseId_value_idx" ON "PrRecord"("memberId", "exerciseId", "value");

-- CreateIndex
CREATE INDEX "PrRecord_gymId_exerciseId_memberId_value_idx" ON "PrRecord"("gymId", "exerciseId", "memberId", "value");

-- AddForeignKey
ALTER TABLE "Membership" ADD CONSTRAINT "Membership_planId_fkey" FOREIGN KEY ("planId") REFERENCES "MembershipPlan"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "PrRecord" ADD CONSTRAINT "PrRecord_proofId_fkey" FOREIGN KEY ("proofId") REFERENCES "Proof"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Payment" ADD CONSTRAINT "Payment_planId_fkey" FOREIGN KEY ("planId") REFERENCES "MembershipPlan"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Proof" ADD CONSTRAINT "Proof_authorId_fkey" FOREIGN KEY ("authorId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "PaymentEvent" ADD CONSTRAINT "PaymentEvent_paymentId_fkey" FOREIGN KEY ("paymentId") REFERENCES "Payment"("id") ON DELETE RESTRICT ON UPDATE CASCADE;


-- Link only unambiguous legacy plans. An unmatched contract needs manual review.
UPDATE "Membership" m SET "planId" = p.id
FROM (SELECT "gymId", name, "pricePaise", min(id) AS id
      FROM "MembershipPlan" GROUP BY "gymId", name, "pricePaise" HAVING count(*) = 1) p
WHERE m."gymId" = p."gymId" AND m."planType" = p.name AND m."feePaise" = p."pricePaise";

CREATE UNIQUE INDEX "JoinRequest_one_pending" ON "JoinRequest" ("gymId", "memberId") WHERE status = 'PENDING';
CREATE UNIQUE INDEX "Payment_one_pending" ON "Payment" ("memberId", "gymId") WHERE status = 'pending';
ALTER TABLE "Proof" ADD CONSTRAINT "proof_status" CHECK (status IN ('PENDING','APPROVED','REJECTED'));
COMMIT;
