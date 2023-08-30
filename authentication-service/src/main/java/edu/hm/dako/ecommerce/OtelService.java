package edu.hm.dako.ecommerce;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.semconv.resource.attributes.ResourceAttributes;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class OtelService {


    @Startup
    public void init() {
        GlobalOpenTelemetry.resetForTest();
        Resource resource = Resource.getDefault()
                .merge(Resource.create(Attributes.of(ResourceAttributes.SERVICE_NAME, "apm-trace-service-2")));

        SdkTracerProvider sdkTracerProvider = SdkTracerProvider.builder()
                .addSpanProcessor(BatchSpanProcessor.builder(OtlpGrpcSpanExporter.builder().build()).build())
                .setResource(resource)
                .build();

        OpenTelemetrySdk.builder()
                .setTracerProvider(sdkTracerProvider)
                //.setMeterProvider(sdkMeterProvider)
                .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                .buildAndRegisterGlobal();

    }

    public Context getParentContext(String spanName, String traceparent) {
        TextMapGetter<ExtractModel> getter = new TextMapGetter<>() {
            @Override
            public String get(ExtractModel carrier, String key) {
                if (carrier.getHeaders().containsKey(key)) {
                    return carrier.getHeaders().get(key);
                }
                return null;
            }

            @Override
            public Iterable<String> keys(ExtractModel carrier) {
                return carrier.getHeaders().keySet();
            }
        };

        ExtractModel model = new ExtractModel();
        model.addHeader("traceparent", traceparent);

        Context extractedContext = W3CTraceContextPropagator.getInstance()
                .extract(Context.current(), model, getter);
        return extractedContext;
    }


}
