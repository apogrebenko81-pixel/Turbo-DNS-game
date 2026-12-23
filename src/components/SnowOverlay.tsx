import { useEffect, useRef } from 'react';

interface SnowOverlayProps {
  theme: 'dark' | 'light';
}

interface Flake {
  x: number;
  y: number;
  r: number;
  speed: number;
  swayAmp: number;
  swaySpeed: number;
  phase: number;
  alpha: number;
}

export function SnowOverlay({ theme }: SnowOverlayProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) return;

    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let width = window.innerWidth;
    let height = window.innerHeight;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);

    const resize = () => {
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = width * dpr;
      canvas.height = height * dpr;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    resize();

    const flakes: Flake[] = Array.from({ length: 28 }, (_, i) => {
      const seed = (i * 9301 + 49297) % 233280;
      const rand = (offset: number) => (((seed + offset * 7919) % 233280) / 233280);
      return {
        x: rand(1) * width,
        y: rand(2) * height,
        r: 1.2 + rand(3) * 1.9,
        speed: 18 + rand(4) * 26,
        swayAmp: 8 + rand(5) * 14,
        swaySpeed: 0.5 + rand(6) * 0.8,
        phase: rand(7) * Math.PI * 2,
        alpha: 0.25 + rand(8) * 0.45,
      };
    });

    let rafId = 0;
    let last = performance.now();

    const draw = (now: number) => {
      const dt = Math.min((now - last) / 1000, 0.05);
      last = now;
      ctx.clearRect(0, 0, width, height);

      const t = now / 1000;
      const rgb = theme === 'dark' ? '241, 245, 249' : '100, 116, 139';

      for (const f of flakes) {
        f.y += f.speed * dt;
        if (f.y > height + 8) {
          f.y = -8;
          f.x = Math.random() * width;
        }
        const drawX = f.x + Math.sin(t * f.swaySpeed + f.phase) * f.swayAmp;
        ctx.beginPath();
        ctx.arc(drawX, f.y, f.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(${rgb}, ${theme === 'dark' ? f.alpha * 0.65 : f.alpha * 0.45})`;
        ctx.fill();
      }

      rafId = window.requestAnimationFrame(draw);
    };

    window.addEventListener('resize', resize);
    rafId = window.requestAnimationFrame(draw);

    return () => {
      window.removeEventListener('resize', resize);
      window.cancelAnimationFrame(rafId);
    };
  }, [theme]);

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      className="pointer-events-none fixed inset-0 z-20 h-full w-full"
    />
  );
}
