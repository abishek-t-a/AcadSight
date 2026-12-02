
import { useEffect, useState } from 'react'

function App() {
    const [backendStatus, setBackendStatus] = useState('Checking...')

    useEffect(() => {
        fetch('http://localhost:8080/api/health')
            .then(response => response.json())
            .then(data => {
                setBackendStatus(data.status)
            })
            .catch(error => {
                console.error('Backend connection failed:', error)
                setBackendStatus('OFFLINE')
            })
    }, [])

    return (
        <div className="min-h-screen bg-slate-950 flex flex-col items-center justify-center">
            <h1 className="text-5xl font-bold text-white">
                AcadSight
            </h1>

            <p className="mt-4 text-lg text-blue-400">
                Your academic journey, in focus.
            </p>

            <p className="mt-6 text-white">
                Backend Status: {backendStatus}
            </p>
        </div>
    )
}

export default App
