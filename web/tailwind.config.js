/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        cinema: {
          bg: '#0a0a0f',
          surface: '#141420',
          card: '#1a1a2e',
          hover: '#22223b',
          accent: '#e50914',
          'accent-hover': '#b81d24',
          gold: '#f5c518',
          text: '#e5e5e5',
          muted: '#a0a0b0',
          border: '#2a2a3e',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
      },
      backgroundImage: {
        'gradient-hero': 'linear-gradient(to right, rgba(10,10,15,0.95) 40%, transparent)',
        'gradient-bottom': 'linear-gradient(to top, rgba(10,10,15,1) 0%, transparent 60%)',
        'gradient-card': 'linear-gradient(to top, rgba(10,10,15,0.9) 0%, transparent 50%)',
      },
      animation: {
        'fade-in': 'fadeIn 0.3s ease-in-out',
        'slide-up': 'slideUp 0.4s ease-out',
        shimmer: 'shimmer 1.5s infinite',
      },
      keyframes: {
        fadeIn: { '0%': { opacity: '0' }, '100%': { opacity: '1' } },
        slideUp: { '0%': { transform: 'translateY(20px)', opacity: '0' }, '100%': { transform: 'translateY(0)', opacity: '1' } },
        shimmer: { '0%': { backgroundPosition: '-200% 0' }, '100%': { backgroundPosition: '200% 0' } },
      },
    },
  },
  plugins: [],
}
