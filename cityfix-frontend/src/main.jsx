import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import './index.css'
import CityFixRoot from './demo/CityFixRoot.jsx'
import { MotionConfig } from 'framer-motion'


createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <MotionConfig reducedMotion="user"><CityFixRoot /></MotionConfig>
    </BrowserRouter>
  </StrictMode>,
)
