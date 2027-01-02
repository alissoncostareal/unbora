import localFont from 'next/font/local';

import type { Metadata } from 'next';

import './globals.css';
import { ErrorWatch } from '@/components/ErrorWatch';
import { ScrollToTop } from '@/components/ScrollToTop';

const figtree = localFont({ src: '../fonts/figtree.woff2', weight: '300 900', variable: '--font-figtree', display: 'swap' });
const archivo = localFont({
  src: '../fonts/archivo.woff2',
  weight: '100 900',
  variable: '--font-archivo',
  display: 'swap',
  declarations: [{ prop: 'font-stretch', value: '62% 125%' }],
});

export const metadata: Metadata = {
  title: 'Unbora Admin',
  description: 'Portal administrativo do Unbora',
  robots: {
    index: false,
    follow: false,
    noarchive: true,
    nosnippet: true,
  },
  icons: {
    icon: '/favicon.svg?v=3',
    shortcut: '/favicon.svg?v=3',
    apple: '/favicon.svg?v=3',
  },
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="pt-BR" className={`${figtree.variable} ${archivo.variable}`}>
      <head>
        <link rel="icon" type="image/svg+xml" href="/favicon.svg?v=3" />
        <link rel="alternate icon" href="/favicon.svg?v=3" />
        <link rel="apple-touch-icon" href="/favicon.svg?v=3" />
      </head>
      <body>
        <ErrorWatch />
        <ScrollToTop />
        {children}
      </body>
    </html>
  );
}
