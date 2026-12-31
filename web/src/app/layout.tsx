import type { Metadata, Viewport } from "next";
import localFont from "next/font/local";
import "./globals.css";

/** The same typeface as the app. Its licence is in google-sans-OFL.txt. */
const sans = localFont({ src: "./google-sans.woff2", weight: "400 700", variable: "--font", display: "swap" });

export const metadata: Metadata = {
  title: "FocusForge",
  description: "Study records from the FocusForge phone app",
  robots: { index: false },
};

export const viewport: Viewport = { colorScheme: "light dark" };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={sans.variable}>
      <body>{children}</body>
    </html>
  );
}
