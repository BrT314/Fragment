import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';
import { App } from './App';
import { FragmentsProvider } from './context/FragmentsContext';

const rootElement = document.getElementById('root');
if (rootElement) {
  createRoot(rootElement).render(
    <StrictMode>
      <FragmentsProvider>
        <App />
      </FragmentsProvider>
    </StrictMode>
  );
}
