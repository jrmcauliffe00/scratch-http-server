/**
 * Network Monitor - Frontend Application
 * 
 * This connects to the Java backend via Server-Sent Events (SSE)
 * to receive real-time network connection updates.
 */

// State
let eventSource = null;
let connections = [];
let isConnected = false;

// DOM Elements
const connectBtn = document.getElementById('connect-btn');
const statusDot = document.getElementById('connection-status');
const statusText = document.getElementById('status-text');
const connectionsBody = document.getElementById('connections-body');
const filterState = document.getElementById('filter-state');
const filterProtocol = document.getElementById('filter-protocol');

// Stats elements
const totalConnections = document.getElementById('total-connections');
const establishedCount = document.getElementById('established-count');
const listeningCount = document.getElementById('listening-count');
const otherCount = document.getElementById('other-count');

/**
 * Toggle SSE connection on/off
 */
function toggleConnection() {
    if (isConnected) {
        disconnect();
    } else {
        connect();
    }
}

/**
 * Connect to the SSE stream
 */
function connect() {
    // Create new EventSource connection to the streaming endpoint
    eventSource = new EventSource('/api/stream');
    
    // Handle successful connection
    eventSource.onopen = () => {
        console.log('SSE connection established');
        updateConnectionStatus(true);
    };
    
    // Handle incoming messages
    eventSource.onmessage = (event) => {
        handleMessage(event);
    };
    
    // Handle errors (including disconnection)
    eventSource.onerror = (error) => {
        console.error('SSE error:', error);
        
        // If we were connected, show disconnected state
        if (isConnected) {
            updateConnectionStatus(false);
        }
        
        // Close the connection
        if (eventSource) {
            eventSource.close();
            eventSource = null;
        }
    };
}

/**
 * Disconnect from the SSE stream
 */
function disconnect() {
    if (eventSource) {
        eventSource.close();
        eventSource = null;
    }
    updateConnectionStatus(false);
    connections = [];
    renderConnections();
}

/**
 * Handle incoming SSE message
 * @param {MessageEvent} event - The SSE message event
 */
function handleMessage(event) {
    try {
        const data = JSON.parse(event.data);
        connections = data;
        updateStats();
        renderConnections();
    } catch (error) {
        console.error('Error parsing SSE data:', error);
    }
}

/**
 * Update connection status UI
 * @param {boolean} connected - Whether connected or not
 */
function updateConnectionStatus(connected) {
    isConnected = connected;
    
    if (connected) {
        statusDot.className = 'status-dot connected';
        statusText.textContent = 'Connected';
        connectBtn.textContent = 'Disconnect';
        connectBtn.classList.add('active');
    } else {
        statusDot.className = 'status-dot disconnected';
        statusText.textContent = 'Disconnected';
        connectBtn.textContent = 'Connect';
        connectBtn.classList.remove('active');
    }
}

/**
 * Calculate and update the stats bar
 */
function updateStats() {
    const total = connections.length;
    const established = connections.filter(c => c.state === 'ESTABLISHED').length;
    const listening = connections.filter(c => c.state === 'LISTEN').length;
    const other = total - established - listening;
    
    totalConnections.textContent = total;
    establishedCount.textContent = established;
    listeningCount.textContent = listening;
    otherCount.textContent = other;
}

/**
 * Get filtered connections based on current filter selections
 * @returns {Array} Filtered connections array
 */
function getFilteredConnections() {
    const stateFilter = filterState.value;
    const protocolFilter = filterProtocol.value;
    
    return connections.filter(conn => {
        // Check state filter
        const stateMatch = stateFilter === 'all' || conn.state === stateFilter;
        
        // Check protocol filter
        const protocolMatch = protocolFilter === 'all' || conn.protocol === protocolFilter;
        
        return stateMatch && protocolMatch;
    });
}

/**
 * Render the connections table with the current (filtered) data
 */
function renderConnections() {
    const filtered = getFilteredConnections();
    
    if (filtered.length === 0) {
        connectionsBody.innerHTML = `
            <tr>
                <td colspan="6" class="empty-state">
                    <p>No connections to display</p>
                    <p>${isConnected ? 'Waiting for data...' : 'Click Connect to start monitoring'}</p>
                </td>
            </tr>
        `;
        return;
    }
    
    // Build table rows
    const rows = filtered.map(conn => {
        const stateClass = getStateClass(conn.state);
        const protocolClass = `protocol-${conn.protocol}`;
        
        return `
            <tr>
                <td class="${protocolClass}">${conn.protocol || '-'}</td>
                <td>${conn.localAddress || '-'}</td>
                <td>${conn.localPort || '-'}</td>
                <td>${conn.remoteAddress || '-'}</td>
                <td>${conn.remotePort || '-'}</td>
                <td><span class="state-badge ${stateClass}">${conn.state || '-'}</span></td>
            </tr>
        `;
    }).join('');
    
    connectionsBody.innerHTML = rows;
}

/**
 * Get the appropriate CSS class for a state badge
 * @param {string} state - The connection state
 * @returns {string} CSS class name
 */
function getStateClass(state) {
    const validStates = ['ESTABLISHED', 'LISTEN', 'TIME_WAIT', 'CLOSE_WAIT'];
    return validStates.includes(state) ? `state-${state}` : 'state-default';
}

// Event listeners for filters
filterState.addEventListener('change', renderConnections);
filterProtocol.addEventListener('change', renderConnections);

// Initialize
renderConnections();
