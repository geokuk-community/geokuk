package cz.geokuk.plugins.kesoid.importek;

public interface IImportBuilder {

	void init();

	void done();

	void addGpxWpt(GpxWpt gpxwpt);
}
