import { AppRoutes } from './routes/AppRoutes'
import { NotificationProvider } from './components/Toast'
import { ConfirmationProvider } from './contexts/ConfirmationContext'

export default function App(){ return <NotificationProvider><ConfirmationProvider><AppRoutes/></ConfirmationProvider></NotificationProvider> }
