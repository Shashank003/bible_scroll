import DeviceActivity

final class StillmodeMonitor: DeviceActivityMonitor {
    override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        StillmodeState.reconcile()
    }
    // Never clear at interval end: the prayer completion or explicit disable owns unlocking.
}
