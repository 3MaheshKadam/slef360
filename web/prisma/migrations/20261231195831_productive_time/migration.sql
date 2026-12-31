-- AlterTable
ALTER TABLE "FocusSession" ADD COLUMN     "time" JSONB;

-- CreateTable
CREATE TABLE "ApplicationDay" (
    "userId" UUID NOT NULL,
    "day" INTEGER NOT NULL,
    "sent" INTEGER NOT NULL,

    CONSTRAINT "ApplicationDay_pkey" PRIMARY KEY ("userId","day")
);

-- AddForeignKey
ALTER TABLE "ApplicationDay" ADD CONSTRAINT "ApplicationDay_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
