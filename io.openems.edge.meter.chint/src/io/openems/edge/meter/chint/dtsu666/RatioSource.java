package io.openems.edge.meter.chint.dtsu666;

/**
 * Where the DTSU666 driver takes the CT and PT ratio from.
 */
public enum RatioSource {
	/**
	 * Use the {@code ctRatio} and {@code ptRatio} from the component
	 * configuration. No ratio register is read. With the defaults (1 and 1.0) the
	 * meter reads exactly as before CT/PT support was added.
	 */
	CONFIG,
	/**
	 * Read IrAt (0x0006) and UrAt (0x0007) from the meter with FC3. Current,
	 * voltage and power stay empty until both have been read once.
	 */
	METER;
}
