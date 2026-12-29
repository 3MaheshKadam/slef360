/*
  Warnings:

  - The primary key for the `FocusSession` table will be changed. If it partially fails, the table could be left without primary key constraint.
  - You are about to drop the column `attemptCount` on the `FocusSession` table. All the data in the column will be lost.
  - You are about to drop the column `plannedSeconds` on the `FocusSession` table. All the data in the column will be lost.
  - You are about to drop the column `trackId` on the `FocusSession` table. All the data in the column will be lost.
  - You are about to drop the column `updatedAt` on the `FocusSession` table. All the data in the column will be lost.
  - The primary key for the `Topic` table will be changed. If it partially fails, the table could be left without primary key constraint.
  - You are about to drop the column `displayName` on the `User` table. All the data in the column will be lost.
  - You are about to drop the `StudyTrack` table. If the table is not empty, all the data it contains will be lost.
  - Added the required column `attempts` to the `FocusSession` table without a default value. This is not possible if the table is not empty.
  - Added the required column `day` to the `FocusSession` table without a default value. This is not possible if the table is not empty.
  - Added the required column `focusSeconds` to the `FocusSession` table without a default value. This is not possible if the table is not empty.
  - Added the required column `topic` to the `FocusSession` table without a default value. This is not possible if the table is not empty.
  - Added the required column `exercise` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `isWeak` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `notes` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `recallQuestion` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `resources` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `userId` to the `Topic` table without a default value. This is not possible if the table is not empty.
  - Added the required column `name` to the `User` table without a default value. This is not possible if the table is not empty.

*/
-- AlterEnum
ALTER TYPE "SessionStatus" ADD VALUE 'REPLACED';

-- DropForeignKey
ALTER TABLE "FocusSession" DROP CONSTRAINT "FocusSession_topicId_fkey";

-- DropForeignKey
ALTER TABLE "FocusSession" DROP CONSTRAINT "FocusSession_trackId_fkey";

-- DropForeignKey
ALTER TABLE "StudyTrack" DROP CONSTRAINT "StudyTrack_userId_fkey";

-- DropForeignKey
ALTER TABLE "Topic" DROP CONSTRAINT "Topic_trackId_fkey";

-- DropIndex
DROP INDEX "FocusSession_userId_startedAt_idx";

-- DropIndex
DROP INDEX "Topic_trackId_name_key";

-- AlterTable
ALTER TABLE "FocusSession" DROP CONSTRAINT "FocusSession_pkey",
DROP COLUMN "attemptCount",
DROP COLUMN "plannedSeconds",
DROP COLUMN "trackId",
DROP COLUMN "updatedAt",
ADD COLUMN     "attempts" INTEGER NOT NULL,
ADD COLUMN     "confidence" INTEGER,
ADD COLUMN     "day" INTEGER NOT NULL,
ADD COLUMN     "focusSeconds" INTEGER NOT NULL,
ADD COLUMN     "practiceMinutes" INTEGER,
ADD COLUMN     "theoryMinutes" INTEGER,
ADD COLUMN     "topic" TEXT NOT NULL,
ADD CONSTRAINT "FocusSession_pkey" PRIMARY KEY ("userId", "id");

-- AlterTable
ALTER TABLE "Topic" DROP CONSTRAINT "Topic_pkey",
ADD COLUMN     "dueDay" INTEGER,
ADD COLUMN     "exercise" TEXT NOT NULL,
ADD COLUMN     "isWeak" BOOLEAN NOT NULL,
ADD COLUMN     "notes" TEXT NOT NULL,
ADD COLUMN     "recallQuestion" TEXT NOT NULL,
ADD COLUMN     "resources" TEXT NOT NULL,
ADD COLUMN     "userId" UUID NOT NULL,
ADD CONSTRAINT "Topic_pkey" PRIMARY KEY ("userId", "id");

-- AlterTable
ALTER TABLE "User" DROP COLUMN "displayName",
ADD COLUMN     "emailVerified" BOOLEAN NOT NULL DEFAULT false,
ADD COLUMN     "image" TEXT,
ADD COLUMN     "name" TEXT NOT NULL,
ADD COLUMN     "updatedAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- DropTable
DROP TABLE "StudyTrack";

-- CreateTable
CREATE TABLE "AuthSession" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "token" TEXT NOT NULL,
    "expiresAt" TIMESTAMPTZ(3) NOT NULL,
    "ipAddress" TEXT,
    "userAgent" TEXT,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "AuthSession_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "Account" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "accountId" TEXT NOT NULL,
    "providerId" TEXT NOT NULL,
    "accessToken" TEXT,
    "refreshToken" TEXT,
    "idToken" TEXT,
    "accessTokenExpiresAt" TIMESTAMPTZ(3),
    "refreshTokenExpiresAt" TIMESTAMPTZ(3),
    "scope" TEXT,
    "password" TEXT,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "Account_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "Verification" (
    "id" UUID NOT NULL,
    "identifier" TEXT NOT NULL,
    "value" TEXT NOT NULL,
    "expiresAt" TIMESTAMPTZ(3) NOT NULL,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "Verification_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "Phone" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "name" TEXT NOT NULL,
    "tokenHash" TEXT NOT NULL,
    "timeZone" TEXT NOT NULL DEFAULT 'UTC',
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "lastSyncAt" TIMESTAMPTZ(3),

    CONSTRAINT "Phone_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "PhoneLink" (
    "codeHash" TEXT NOT NULL,
    "userId" UUID NOT NULL,
    "challenge" TEXT NOT NULL,
    "phoneName" TEXT NOT NULL,
    "expiresAt" TIMESTAMPTZ(3) NOT NULL,

    CONSTRAINT "PhoneLink_pkey" PRIMARY KEY ("codeHash")
);

-- CreateTable
CREATE TABLE "StudySettings" (
    "userId" UUID NOT NULL,
    "dailyMinutes" INTEGER NOT NULL,
    "careerGoal" TEXT NOT NULL,

    CONSTRAINT "StudySettings_pkey" PRIMARY KEY ("userId")
);

-- CreateTable
CREATE TABLE "Track" (
    "userId" UUID NOT NULL,
    "id" UUID NOT NULL,
    "name" TEXT NOT NULL,
    "createdAt" TIMESTAMPTZ(3) NOT NULL,

    CONSTRAINT "Track_pkey" PRIMARY KEY ("userId","id")
);

-- CreateTable
CREATE TABLE "Routine" (
    "userId" UUID NOT NULL,
    "id" UUID NOT NULL,
    "name" TEXT NOT NULL,
    "dayBits" INTEGER NOT NULL,
    "startMinute" INTEGER NOT NULL,
    "endMinute" INTEGER NOT NULL,
    "mode" "StudyMode" NOT NULL,
    "isOn" BOOLEAN NOT NULL,

    CONSTRAINT "Routine_pkey" PRIMARY KEY ("userId","id")
);

-- CreateTable
CREATE TABLE "PhoneDay" (
    "userId" UUID NOT NULL,
    "day" INTEGER NOT NULL,
    "productiveMinutes" INTEGER NOT NULL,
    "distractingMinutes" INTEGER NOT NULL,
    "otherMinutes" INTEGER NOT NULL,

    CONSTRAINT "PhoneDay_pkey" PRIMARY KEY ("userId","day")
);

-- CreateTable
CREATE TABLE "Edit" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "target" TEXT NOT NULL,
    "targetId" TEXT NOT NULL,
    "field" TEXT NOT NULL,
    "before" JSONB NOT NULL,
    "after" JSONB NOT NULL,
    "refused" BOOLEAN NOT NULL DEFAULT false,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "Edit_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "AuthSession_token_key" ON "AuthSession"("token");

-- CreateIndex
CREATE INDEX "AuthSession_userId_idx" ON "AuthSession"("userId");

-- CreateIndex
CREATE INDEX "Account_userId_idx" ON "Account"("userId");

-- CreateIndex
CREATE UNIQUE INDEX "Account_providerId_accountId_key" ON "Account"("providerId", "accountId");

-- CreateIndex
CREATE INDEX "Verification_identifier_idx" ON "Verification"("identifier");

-- CreateIndex
CREATE UNIQUE INDEX "Phone_tokenHash_key" ON "Phone"("tokenHash");

-- CreateIndex
CREATE INDEX "Phone_userId_idx" ON "Phone"("userId");

-- CreateIndex
CREATE INDEX "PhoneLink_userId_idx" ON "PhoneLink"("userId");

-- CreateIndex
CREATE UNIQUE INDEX "Edit_userId_target_targetId_field_key" ON "Edit"("userId", "target", "targetId", "field");

-- CreateIndex
CREATE INDEX "FocusSession_userId_day_idx" ON "FocusSession"("userId", "day");

-- CreateIndex
CREATE INDEX "Topic_userId_trackId_idx" ON "Topic"("userId", "trackId");

-- AddForeignKey
ALTER TABLE "AuthSession" ADD CONSTRAINT "AuthSession_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Account" ADD CONSTRAINT "Account_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Phone" ADD CONSTRAINT "Phone_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "PhoneLink" ADD CONSTRAINT "PhoneLink_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "StudySettings" ADD CONSTRAINT "StudySettings_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Track" ADD CONSTRAINT "Track_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Topic" ADD CONSTRAINT "Topic_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Topic" ADD CONSTRAINT "Topic_userId_trackId_fkey" FOREIGN KEY ("userId", "trackId") REFERENCES "Track"("userId", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Routine" ADD CONSTRAINT "Routine_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "PhoneDay" ADD CONSTRAINT "PhoneDay_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "Edit" ADD CONSTRAINT "Edit_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
