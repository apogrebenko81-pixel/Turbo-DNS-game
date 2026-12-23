import { useEffect, useRef } from 'react';

interface SnowOverlayProps {
  theme: 'dark' | 'light';
}

interface Flake {
  x: number;
  y: number;
  radius: number;
  speedY: number;
  driftX: number;
  swayAmp: number;
  swaySpeed: number;
  phase: number;
  angle: number;
  spin: number;
  alpha: number;
  crystal: boolean;
}

function drawCrystalSnowflake(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  r: number,
  angle: number,
  color: string,
  alpha: number
) {
  ctx.save();
  ctx.translate(x, y);
  ctx.rotate(angle);
  ctx.strokeStyle = `rgba(${color}, ${alpha})`;
  ctx.lineWidth = Math.max(0.9, r * 0.14);
  ctx.lineCap = 'round';

  for (let i = 0; i < 6; i += 1) {
    ctx.rotate(Math.PI / 3);
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.lineTo(0, -r);
    // Small delicate V-branches along each arm
    const b1 = -r * 0.56;
    const bl1 = r * 0.28;
    ctx.moveTo(0, b1);
    ctx.lineTo(-bl1 * 0.72, b1 - bl1 * 0.62);
    ctx.moveTo(0, b1);
    ctx.lineTo(bl1 * 0.72, b1 - bl1 * 0.62);
    ctx.stroke();
  }

  ctx.restore();
}

function drawSnowDrift(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  theme: 'dark' | 'light',
  buildProgress: number
) {
  const maxDrift = Math.min(34, Math.max(22, height * 0.04));
  const driftH = maxDrift * buildProgress;

  // Back softer layer
  ctx.beginPath();
  ctx.moveTo(0, height);
  ctx.lineTo(0, height - driftH * 0.85);
  ctx.bezierCurveTo(
    width * 0.18,
    height - driftH * 1.45,
    width * 0.34,
    height - driftH * 0.4,
    width * 0.54,
    height - driftH * 0.95
  );
  ctx.bezierCurveTo(
    width * 0.74,
    height - driftH * 1.5,
    width * 0.88,
    height - driftH * 0.55,
    width,
    height - driftH * 0.9
  );
  ctx.lineTo(width, height);
  ctx.closePath();

  const backGrad = ctx.createLinearGradient(0, height - driftH * 1.5, 0, height);
  if (theme === 'dark') {
    backGrad.addColorStop(0, 'rgba(203, 213, 225, 0.22)');
    backGrad.addColorStop(1, 'rgba(148, 163, 184, 0.30)');
  } else {
    backGrad.addColorStop(0, 'rgba(186, 206, 228, 0.42)');
    backGrad.addColorStop(1, 'rgba(226, 232, 240, 0.55)');
  }
  ctx.fillStyle = backGrad;
  ctx.fill();

  // Front crisp snow layer
  ctx.beginPath();
  ctx.moveTo(0, height);
  ctx.lineTo(0, height - driftH * 0.5);
  ctx.bezierCurveTo(
    width * 0.14,
    height - driftH * 0.95,
    width * 0.28,
    height - driftH * 0.2,
    width * 0.45,
    height - driftH * 0.68
  );
  ctx.bezierCurveTo(
    width * 0.62,
    height - driftH * 1.15,
    width * 0.8,
    height - driftH * 0.25,
    width,
    height - driftH * 0.62
  );
  ctx.lineTo(width, height);
  ctx.closePath();

  const frontGrad = ctx.createLinearGradient(0, height - driftH * 1.2, 0, height);
  if (theme === 'dark') {
    frontGrad.addColorStop(0, 'rgba(241, 245, 249, 0.68)');
    frontGrad.addColorStop(1, 'rgba(203, 213, 225, 0.82)');
  } else {
    frontGrad.addColorStop(0, 'rgba(255, 255, 255, 0.85)');
    frontGrad.addColorStop(1, 'rgba(226, 232, 240, 0.95)');
  }
  ctx.fillStyle = frontGrad;
  ctx.fill();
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

    const makeFlake = (startRandomY: boolean): Flake => {
      const crystal = Math.random() > 0.35;
      const radius = crystal ? 4.5 + Math.random() * 5.2 : 1.6 + Math.random() * 2.2;
      return {
        x: Math.random() * width,
        y: startRandomY ? Math.random() * height : -radius - Math.random() * 40,
        radius,
        speedY: crystal ? 22 + Math.random() * 28 : 14 + Math.random() * 20,
        driftX: (Math.random() - 0.5) * 10,
        swayAmp: 12 + Math.random() * 22,
        swaySpeed: 0.45 + Math.random() * 0.7,
        phase: Math.random() * Math.PI * 2,
        angle: Math.random() * Math.PI * 2,
        spin: (Math.random() - 0.5) * 0.6,
        alpha: crystal ? 0.52 + Math.random() * 0.38 : 0.25 + Math.random() * 0.35,
        crystal,
      };
    };

    const flakes: Flake[] = Array.from({ length: 34 }, () => makeFlake(true));

    let rafId = 0;
    let last = performance.now();
    const bootTime = last;

    const draw = (now: number) => {
      const dt = Math.min((now - last) / 1000, 0.05);
      last = now;
      ctx.clearRect(0, 0, width, height);

      const t = now / 1000;
      const rgb = theme === 'dark' ? '241, 245, 249' : '118, 145, 178';

      // Soft accumulated snowdrift grows smoothly over first 10 seconds
      const buildProgress = Math.min(1, 0.45 + ((now - bootTime) / 10000) * 0.55);
      drawSnowDrift(ctx, width, height, theme, buildProgress);

      for (const f of flakes) {
        f.y += f.speedY * dt;
        f.x += f.driftX * dt;
        f.angle += f.spin * dt;

        if (f.y > height + f.radius + 8) {
          f.y = -f.radius - 10;
          f.x = Math.random() * width;
        }
        if (f.x < -30) f.x = width + 20;
        if (f.x > width + 30) f.x = -20;

        const swayX = f.x + Math.sin(t * f.swaySpeed + f.phase) * f.swayAmp;
        const opacity = theme === 'dark' ? f.alpha : f.alpha * 0.72;

        if (f.crystal) {
          drawCrystalSnowflake(ctx, swayX, f.y, f.radius, f.angle, rgb, opacity);
        } else {
          ctx.beginPath();
          ctx.arc(swayX, f.y, f.radius, 0, Math.PI * 2);
          ctx.fillStyle = `rgba(${rgb}, ${opacity})`;
          ctx.fill();
        }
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
