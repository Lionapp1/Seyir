import type { Metadata, Viewport } from "next";
import type { ReactNode } from "react";
import "./globals.css";
export const metadata: Metadata = { title: "Seyir — Türkçe video keşfi", description: "Türkçe videoları keşfet, izle ve kendi seyir alanını oluştur.", applicationName: "Seyir", manifest: "/manifest.webmanifest", appleWebApp: { capable: true, statusBarStyle: "black-translucent", title: "Seyir" }, icons: { icon: "/icon.svg", apple: "/icon.svg" } };
export const viewport: Viewport = { themeColor: "#f6f7fb", width: "device-width", initialScale: 1, viewportFit: "cover" };
export default function RootLayout({ children }: Readonly<{ children: ReactNode }>) { return <html lang="tr"><body>{children}</body></html>; }