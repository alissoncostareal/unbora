import Link from 'next/link';

import { cn } from '@/lib/cn';

export function Brand({ className }: { className?: string }) {
  return <Link href="/" className={cn('font-display text-[1.7rem] leading-none font-extrabold tracking-[-0.04em]', className)}>unbora.</Link>;
}
