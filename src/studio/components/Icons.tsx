import React from 'react';

interface IconProps {
  size?: number;
  className?: string;
}

const base = (size: number, className?: string) => ({
  width: size,
  height: size,
  viewBox: '0 0 16 16',
  fill: 'none',
  stroke: 'currentColor',
  strokeWidth: 1.6,
  strokeLinecap: 'round' as const,
  strokeLinejoin: 'round' as const,
  className,
  'aria-hidden': true as const,
});

export const IconChevronDown: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M4.2 6.2 8 10l3.8-3.8" />
  </svg>
);

export const IconChevronRight: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M6.2 4.2 10 8l-3.8 3.8" />
  </svg>
);

export const IconClose: React.FC<IconProps> = ({ size = 14, className }) => (
  <svg {...base(size, className)}>
    <path d="M4 4l8 8M12 4l-8 8" />
  </svg>
);

export const IconPlus: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M8 3.2v9.6M3.2 8h9.6" />
  </svg>
);

export const IconMinus: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M3.5 8h9" />
  </svg>
);

export const IconMore: React.FC<IconProps> = ({ size = 15, className }) => (
  <svg {...base(size, className)} fill="currentColor" stroke="none">
    <circle cx="3.5" cy="8" r="1.2" />
    <circle cx="8" cy="8" r="1.2" />
    <circle cx="12.5" cy="8" r="1.2" />
  </svg>
);

export const IconGrid: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <rect x="2.2" y="2.2" width="4.6" height="4.6" rx="1.2" />
    <rect x="9.2" y="2.2" width="4.6" height="4.6" rx="1.2" />
    <rect x="2.2" y="9.2" width="4.6" height="4.6" rx="1.2" />
    <rect x="9.2" y="9.2" width="4.6" height="4.6" rx="1.2" />
  </svg>
);

export const IconSize: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <rect x="2.2" y="3.2" width="11.6" height="9.6" rx="2.2" />
    <path d="M6.2 3.2v9.6" strokeDasharray="1.6 1.6" />
  </svg>
);

export const IconPlay: React.FC<IconProps> = ({ size = 12, className }) => (
  <svg {...base(size, className)}>
    <path d="M4.5 3.2 12.2 8 4.5 12.8V3.2Z" fill="currentColor" strokeLinejoin="round" />
  </svg>
);

export const IconInspect: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M2.5 5.2V3.5a1 1 0 0 1 1-1h1.7M10.8 2.5h1.7a1 1 0 0 1 1 1v1.7M13.5 10.8v1.7a1 1 0 0 1-1 1h-1.7M5.2 13.5H3.5a1 1 0 0 1-1-1v-1.7" />
    <rect x="5.5" y="5.5" width="5" height="5" rx="1" />
  </svg>
);

export const IconSliders: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M2.5 4.5h11M2.5 8h11M2.5 11.5h11" />
    <circle cx="5.5" cy="4.5" r="1.4" fill="currentColor" />
    <circle cx="10.5" cy="8" r="1.4" fill="currentColor" />
    <circle cx="6.8" cy="11.5" r="1.4" fill="currentColor" />
  </svg>
);

export const IconBook: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M2.5 3.5a1.5 1.5 0 0 1 1.5-1.5h3.2A1.8 1.8 0 0 1 8 3.6V13a1.6 1.6 0 0 0-1.5-1H4a1.5 1.5 0 0 0-1.5 1V3.5Z" />
    <path d="M13.5 3.5A1.5 1.5 0 0 0 12 2H8.8A1.8 1.8 0 0 0 8 3.6V13a1.6 1.6 0 0 1 1.5-1H12a1.5 1.5 0 0 1 1.5 1V3.5Z" />
  </svg>
);

export const IconSpark: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M8 1.8 9.4 6.6 14.2 8 9.4 9.4 8 14.2 6.6 9.4 1.8 8 6.6 6.6 8 1.8Z" />
  </svg>
);

export const IconSearch: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <circle cx="7" cy="7" r="4.3" />
    <path d="m10.3 10.3 3.2 3.2" />
  </svg>
);

export const IconTrash: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M3 4.5h10M6.2 4.5V3.2a.7.7 0 0 1 .7-.7h2.2a.7.7 0 0 1 .7.7v1.3M4.5 4.5l.6 8.2a1 1 0 0 0 1 .9h3.8a1 1 0 0 0 1-.9l.6-8.2" />
  </svg>
);

export const IconWrap: React.FC<IconProps> = ({ size = 12, className }) => (
  <svg {...base(size, className)}>
    <path d="M2.5 4h11M2.5 8h8.5a2 2 0 1 1 0 4H8.5M10 10.5 8.2 12l1.8 1.5M2.5 12h3" />
  </svg>
);

export const IconPhone: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <rect x="4.2" y="1.8" width="7.6" height="12.4" rx="1.8" />
    <path d="M7.2 11.8h1.6" />
  </svg>
);

export const IconAlert: React.FC<IconProps> = ({ size = 13, className }) => (
  <svg {...base(size, className)}>
    <path d="M8 2.4 14 13H2L8 2.4Z" />
    <path d="M8 6.4v2.8M8 11.1h.01" />
  </svg>
);

export const IconLauncherDots: React.FC<IconProps> = ({ size = 12, className }) => (
  <svg {...base(size, className)} fill="currentColor" stroke="none">
    <circle cx="4.5" cy="4.5" r="1.2" />
    <circle cx="8" cy="4.5" r="1.2" />
    <circle cx="11.5" cy="4.5" r="1.2" />
    <circle cx="4.5" cy="8" r="1.2" />
    <circle cx="8" cy="8" r="1.2" />
    <circle cx="11.5" cy="8" r="1.2" />
    <circle cx="4.5" cy="11.5" r="1.2" />
    <circle cx="8" cy="11.5" r="1.2" />
    <circle cx="11.5" cy="11.5" r="1.2" />
  </svg>
);
