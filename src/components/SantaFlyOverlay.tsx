import { useEffect, useState } from 'react';

interface SantaFlyOverlayProps {
  triggerCount: number;
  onActiveChange?: (active: boolean) => void;
}

export function SantaFlyOverlay({
  triggerCount,
  onActiveChange,
}: SantaFlyOverlayProps) {
  const [flightId, setFlightId] = useState<number | null>(null);

  useEffect(() => {
    if (triggerCount <= 0) return;
    setFlightId(triggerCount);
    onActiveChange?.(true);
    const timer = window.setTimeout(() => {
      setFlightId((current) => {
        if (current === triggerCount) {
          onActiveChange?.(false);
          return null;
        }
        return current;
      });
    }, 2400);
    return () => window.clearTimeout(timer);
  }, [triggerCount, onActiveChange]);

  if (flightId === null) return null;

  return (
    <span
      key={flightId}
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 overflow-hidden rounded-[inherit]"
    >
      <style>{`
        @keyframes santaButtonBg {
          0% { opacity: 0; }
          10% { opacity: 1; }
          88% { opacity: 1; }
          100% { opacity: 0; }
        }
        @keyframes santaButtonFlightFallback {
          0% {
            left: -120px;
            transform: translateY(-50%) rotate(-3deg);
          }
          50% {
            transform: translateY(calc(-50% - 2px)) rotate(1.5deg);
          }
          100% {
            left: calc(100% + 12px);
            transform: translateY(calc(-50% - 1px)) rotate(-2.5deg);
          }
        }
        @keyframes reindeerButtonBob {
          0%, 100% { transform: translateY(0px); }
          50% { transform: translateY(-3px); }
        }
        @keyframes btnSparkle {
          0%, 100% { opacity: 0.25; }
          50% { opacity: 1; }
        }
      `}</style>

      {/* Festive winter sky backdrop inside the button */}
      <span
        className="absolute inset-0 bg-gradient-to-r from-[#0B1F2E] via-[#0F3530] to-[#0B1F2E]"
        style={{ animation: 'santaButtonBg 2.4s ease-in-out forwards' }}
      />

      {/* Twinkling mini stars inside the button */}
      <span
        className="absolute inset-0"
        style={{ animation: 'santaButtonBg 2.4s ease-in-out forwards' }}
      >
        <span className="absolute top-[22%] left-[14%] h-1 w-1 rounded-full bg-amber-200" style={{ animation: 'btnSparkle 0.7s infinite' }} />
        <span className="absolute top-[68%] left-[28%] h-1 w-1 rounded-full bg-white/80" style={{ animation: 'btnSparkle 0.9s 0.2s infinite' }} />
        <span className="absolute top-[26%] left-[48%] h-1 w-1 rounded-full bg-emerald-200" style={{ animation: 'btnSparkle 0.6s 0.1s infinite' }} />
        <span className="absolute top-[72%] left-[64%] h-1 w-1 rounded-full bg-amber-100" style={{ animation: 'btnSparkle 0.8s 0.3s infinite' }} />
        <span className="absolute top-[20%] left-[82%] h-1 w-1 rounded-full bg-white/90" style={{ animation: 'btnSparkle 0.75s 0.15s infinite' }} />
        <span className="absolute top-[62%] left-[90%] h-0.5 w-0.5 rounded-full bg-amber-200" />
      </span>

      {/* Santa sleigh + reindeer gliding inside the button */}
      <span
        className="absolute top-1/2 block will-change-transform"
        style={{
          animation: 'santaButtonFlightFallback 2.35s linear forwards',
        }}
      >
        <svg
          width="116"
          height="42"
          viewBox="0 0 220 76"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          className="block drop-shadow-[0_2px_6px_rgba(0,0,0,0.5)]"
        >
          {/* Golden stardust trail */}
          <g>
            <circle cx="8" cy="54" r="2.6" fill="#FDE68A" style={{ animation: 'btnSparkle 0.45s infinite' }} />
            <circle cx="22" cy="46" r="1.9" fill="#FEF3C7" opacity="0.85" />
            <circle cx="34" cy="58" r="3.0" fill="#FBBF24" style={{ animation: 'btnSparkle 0.4s 0.12s infinite' }} />
            <circle cx="44" cy="42" r="2.0" fill="#34D399" opacity="0.9" />
            <circle cx="16" cy="61" r="1.6" fill="#FFFFFF" opacity="0.8" />
          </g>

          {/* Golden reins */}
          <path
            d="M112 41 Q136 50 162 34"
            stroke="#FBBF24"
            strokeWidth="2.2"
            strokeLinecap="round"
            fill="none"
          />

          {/* Gift bag */}
          <path d="M56 40 C53 28 60 18 70 20 C79 22 82 31 80 41 Z" fill="#10B981" />
          <rect x="63" y="17" width="9" height="4" rx="2" fill="#FBBF24" />

          {/* Santa */}
          <g>
            <path d="M82 42 C82 29 88 23 96 23 C104 23 109 30 109 42 Z" fill="#DC2626" />
            <rect x="101" y="36" width="11" height="5" rx="2.5" fill="#F8FAFC" />
            <circle cx="97" cy="18" r="6.5" fill="#FDBA74" />
            <path d="M92 20 C93 28 103 29 105 20 C101 22 95 22 92 20 Z" fill="#FFFFFF" />
            <path d="M90 14 C89 5 99 2 106 7 L101 13 Z" fill="#DC2626" />
            <path d="M90 14 C82 13 78 17 80 19 C83 20 88 16 91 15 Z" fill="#DC2626" />
            <rect x="89" y="12" width="15" height="4" rx="2" fill="#F8FAFC" />
            <circle cx="78" cy="18" r="3" fill="#FFFFFF" />
          </g>

          {/* Sleigh */}
          <g>
            <path
              d="M50 64 C46 64 44 60 47 57 L51 57 C49 59 50 61 54 61 L110 61 C118 61 123 56 122 50"
              stroke="#FBBF24"
              strokeWidth="3.2"
              strokeLinecap="round"
              fill="none"
            />
            <line x1="66" y1="54" x2="66" y2="61" stroke="#F59E0B" strokeWidth="2.6" />
            <line x1="100" y1="54" x2="100" y2="61" stroke="#F59E0B" strokeWidth="2.6" />
            <path
              d="M50 40 L58 38 C62 45 72 46 82 42 L110 39 C116 39 120 44 117 50 C115 54 109 56 102 56 L60 56 C53 56 48 49 50 40 Z"
              fill="#EF4444"
            />
            <path
              d="M50 40 L58 38 C62 45 72 46 82 42 L110 39"
              stroke="#FBBF24"
              strokeWidth="2.4"
              strokeLinecap="round"
              fill="none"
            />
          </g>

          {/* Flying Reindeer (Rudolph) */}
          <g style={{ animation: 'reindeerButtonBob 0.42s ease-in-out infinite' }}>
            <line x1="156" y1="47" x2="144" y2="58" stroke="#92400E" strokeWidth="3.5" strokeLinecap="round" />
            <line x1="161" y1="48" x2="152" y2="60" stroke="#B45309" strokeWidth="3.2" strokeLinecap="round" />
            <line x1="182" y1="45" x2="194" y2="54" stroke="#B45309" strokeWidth="3.5" strokeLinecap="round" />
            <line x1="184" y1="42" x2="199" y2="46" stroke="#92400E" strokeWidth="3.2" strokeLinecap="round" />
            <ellipse cx="149" cy="40" rx="4" ry="2.5" fill="#F8FAFC" />
            <ellipse cx="169" cy="42" rx="18" ry="8.5" fill="#B45309" />
            <path d="M179 34 L187 39" stroke="#DC2626" strokeWidth="3.5" strokeLinecap="round" />
            <circle cx="185" cy="40" r="2.2" fill="#FBBF24" />
            <path d="M179 38 L188 22 L195 26 L186 41 Z" fill="#B45309" />
            <ellipse cx="196" cy="23" rx="8.5" ry="5.5" transform="rotate(-10 196 23)" fill="#D97706" />
            <ellipse cx="187" cy="20" rx="4" ry="2" transform="rotate(-35 187 20)" fill="#92400E" />
            <path
              d="M190 18 L187 6 M187 11 L182 8 M189 9 L193 5 M193 17 L196 5 M195 10 L201 8"
              stroke="#FDE68A"
              strokeWidth="2.1"
              strokeLinecap="round"
            />
            <circle cx="196" cy="21" r="1.3" fill="#0F172A" />
            <circle cx="205" cy="23" r="5.5" fill="#EF4444" opacity="0.45" />
            <circle cx="205" cy="23" r="3" fill="#EF4444" />
          </g>
        </svg>
      </span>
    </span>
  );
}
