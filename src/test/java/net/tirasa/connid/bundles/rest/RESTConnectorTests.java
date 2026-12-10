/**
 * Copyright (C) 2016 ConnId (connid-dev@googlegroups.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package net.tirasa.connid.bundles.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.identityconnectors.common.CollectionUtil;
import org.identityconnectors.common.security.GuardedString;
import org.identityconnectors.framework.api.APIConfiguration;
import org.identityconnectors.framework.api.ConnectorFacade;
import org.identityconnectors.framework.api.ConnectorFacadeFactory;
import org.identityconnectors.framework.common.exceptions.ConnectorException;
import org.identityconnectors.framework.common.objects.Attribute;
import org.identityconnectors.framework.common.objects.AttributeBuilder;
import org.identityconnectors.framework.common.objects.AttributeUtil;
import org.identityconnectors.framework.common.objects.ConnectorObject;
import org.identityconnectors.framework.common.objects.Name;
import org.identityconnectors.framework.common.objects.ObjectClass;
import org.identityconnectors.framework.common.objects.ObjectClassInfo;
import org.identityconnectors.framework.common.objects.OperationOptionsBuilder;
import org.identityconnectors.framework.common.objects.ResultsHandler;
import org.identityconnectors.framework.common.objects.Schema;
import org.identityconnectors.framework.common.objects.SyncDelta;
import org.identityconnectors.framework.common.objects.SyncResultsHandler;
import org.identityconnectors.framework.common.objects.Uid;
import org.identityconnectors.test.common.TestHelpers;
import org.junit.jupiter.api.Test;

public class RESTConnectorTests extends AbstractTests {

    private static void configureScripts(final RESTConfiguration conf) {
        conf.setConnectionInitScriptFileName(RESTConnectorTests.class.getResource("ConnectionInit.groovy").getPath());
        conf.setHealthCheckScriptFileName(RESTConnectorTests.class.getResource("HealthCheck.groovy").getPath());
        conf.setTestScriptFileName(RESTConnectorTests.class.getResource("TestScript.groovy").getPath());
        conf.setSchemaScriptFileName(RESTConnectorTests.class.getResource("SchemaScript.groovy").getPath());
        conf.setSearchScriptFileName(RESTConnectorTests.class.getResource("SearchScript.groovy").getPath());
        conf.setSyncScriptFileName(RESTConnectorTests.class.getResource("SyncScript.groovy").getPath());
        conf.setAuthenticateScriptFileName(RESTConnectorTests.class.getResource("AuthenticateScript.groovy").getPath());
        conf.setCreateScriptFileName(RESTConnectorTests.class.getResource("CreateScript.groovy").getPath());
        conf.setUpdateScriptFileName(RESTConnectorTests.class.getResource("UpdateScript.groovy").getPath());
        conf.setDeleteScriptFileName(RESTConnectorTests.class.getResource("DeleteScript.groovy").getPath());
    }

    private RESTConfiguration defaultConfiguration() {
        RESTConfiguration conf = new RESTConfiguration();
        conf.setBaseAddress(BASE_ADDRESS);
        conf.setUsername("admin");
        conf.setPassword(new GuardedString("password".toCharArray()));
        configureScripts(conf);
        conf.setExtendedAttributes("{ \"testId\": \"testValue\"}");
        return conf;
    }

    private RESTConfiguration oAuthConfiguration() {
        RESTConfiguration conf = new RESTConfiguration();
        conf.setBaseAddress(BASE_ADDRESS);
        conf.setUsername("admin");
        conf.setPassword(new GuardedString("password".toCharArray()));
        conf.setClientId("admin");
        conf.setClientSecret("password");
        conf.setAccessTokenBaseAddress("/users/oauth/token");
        conf.setAccessTokenNodeId("access_token");
        configureScripts(conf);
        return conf;
    }

    private ConnectorFacade newDefaultFacade() {
        ConnectorFacadeFactory factory = ConnectorFacadeFactory.getInstance();
        APIConfiguration impl = TestHelpers.createTestConfiguration(RESTConnector.class, defaultConfiguration());
        impl.getResultsHandlerConfiguration().setFilteredResultsHandlerInValidationMode(true);
        return factory.newInstance(impl);
    }

    private ConnectorFacade newOAuthFacade() {
        ConnectorFacadeFactory factory = ConnectorFacadeFactory.getInstance();
        APIConfiguration impl = TestHelpers.createTestConfiguration(RESTConnector.class, oAuthConfiguration());
        impl.getResultsHandlerConfiguration().setFilteredResultsHandlerInValidationMode(true);
        return factory.newInstance(impl);
    }

    @Test
    public void test() {
        newDefaultFacade().test();
    }

    @Test
    public void schema() {
        Schema schema = newDefaultFacade().schema();
        assertNotNull(schema);
        assertEquals(1, schema.getObjectClassInfo().size());

        ObjectClassInfo oci = schema.getObjectClassInfo().iterator().next();
        assertNotNull(oci);
        assertEquals(ObjectClass.ACCOUNT_NAME, oci.getType());

        assertFalse(oci.getAttributeInfo().isEmpty());
    }

    private Set<Attribute> getUniqueSample() {
        String uuid = UUID.randomUUID().toString();

        Set<Attribute> attrs = new HashSet<>();
        attrs.add(new Name("username" + uuid));
        attrs.add(AttributeBuilder.buildPassword(uuid.toCharArray()));
        attrs.add(AttributeBuilder.build("firstName", CollectionUtil.newSet("firstName")));
        attrs.add(AttributeBuilder.build("surname", CollectionUtil.newSet("surname")));
        attrs.add(AttributeBuilder.build("email", CollectionUtil.newSet("email")));

        return attrs;
    }

    private Uid doCreate() {
        return newDefaultFacade().create(
                ObjectClass.ACCOUNT,
                getUniqueSample(),
                new OperationOptionsBuilder().build());
    }

    @Test
    public void create() {
        Uid created = doCreate();
        assertNotNull(created);
    }

    @Test
    public void update() {
        Uid created = doCreate();

        Set<Attribute> replaceAttributes = new HashSet<>();
        replaceAttributes.add(AttributeBuilder.build("email", CollectionUtil.newSet("updatedEmail")));

        Uid updated = newDefaultFacade().update(
                ObjectClass.ACCOUNT,
                created,
                replaceAttributes,
                new OperationOptionsBuilder().build());
        assertEquals(created, updated);

        ConnectorObject read = newDefaultFacade().getObject(
                ObjectClass.ACCOUNT, updated, new OperationOptionsBuilder().build());
        Attribute email = AttributeUtil.find("email", read.getAttributes());
        assertNotNull(email);
        assertEquals("updatedEmail", AttributeUtil.getStringValue(email));
    }

    @Test
    public void delete() {
        Uid created = doCreate();

        newDefaultFacade().delete(ObjectClass.ACCOUNT, created, new OperationOptionsBuilder().build());

        ConnectorObject read = newDefaultFacade().getObject(
                ObjectClass.ACCOUNT, created, new OperationOptionsBuilder().build());
        assertNull(read);
    }

    @Test
    public void getObject() {
        Uid created = doCreate();

        ConnectorObject read = newDefaultFacade().getObject(
                ObjectClass.ACCOUNT, created, new OperationOptionsBuilder().build());
        assertNotNull(read);
        assertEquals(created, read.getUid());
        assertFalse(read.getAttributes().isEmpty());
    }

    @Test
    public void search() {
        doCreate();
        doCreate();
        doCreate();

        final List<ConnectorObject> result = new ArrayList<>();
        newDefaultFacade().search(ObjectClass.ACCOUNT,
                null,
                new ResultsHandler() {

            @Override
            public boolean handle(final ConnectorObject connectorObject) {
                result.add(connectorObject);
                return true;
            }
        }, new OperationOptionsBuilder().build());

        assertEquals(3, result.size());
    }

    @Test
    public void sync() {
        assertNotNull(newDefaultFacade().getLatestSyncToken(ObjectClass.ACCOUNT));

        doCreate();
        doCreate();

        final List<SyncDelta> result = new ArrayList<>();
        newDefaultFacade().sync(ObjectClass.ACCOUNT,
                null,
                new SyncResultsHandler() {

            @Override
            public boolean handle(final SyncDelta delta) {
                result.add(delta);
                return true;
            }

        }, new OperationOptionsBuilder().build());

        assertEquals(2, result.size());
    }

    @Test
    public void authenticate() {
        Uid created = doCreate();

        // first update to set test credentials
        Set<Attribute> replaceAttributes = new HashSet<>();
        replaceAttributes.add(new Name("username"));
        replaceAttributes.add(AttributeBuilder.buildPassword("password".toCharArray()));

        Uid updated = newDefaultFacade().update(
                ObjectClass.ACCOUNT,
                created,
                replaceAttributes,
                new OperationOptionsBuilder().build());
        assertEquals(created, updated);

        // then check for successful authentication
        Uid authenticated = newDefaultFacade().authenticate(
                ObjectClass.ACCOUNT,
                "username",
                new GuardedString("password".toCharArray()),
                new OperationOptionsBuilder().build());
        assertEquals(created, authenticated);

        // finally check for unsuccessful authentication
        try {
            newDefaultFacade().authenticate(
                    ObjectClass.ACCOUNT,
                    "username",
                    new GuardedString("password2".toCharArray()),
                    new OperationOptionsBuilder().build());
            fail();
        } catch (ConnectorException e) {
            assertTrue(e.getCause().getMessage().startsWith("Could not authenticate"));
        }
    }

    @Test
    public void oAuth() {
        ConnectorFacade facade = newOAuthFacade();
        assertNotNull(facade);

        Uid created = newOAuthFacade().create(
                ObjectClass.ACCOUNT,
                getUniqueSample(),
                new OperationOptionsBuilder().build());

        assertNotNull(created);

        final List<ConnectorObject> result = new ArrayList<>();
        newOAuthFacade().search(ObjectClass.ACCOUNT,
                null,
                new ResultsHandler() {

                    @Override
                    public boolean handle(final ConnectorObject connectorObject) {
                        result.add(connectorObject);
                        return true;
                    }
                }, new OperationOptionsBuilder().build());

        assertEquals(1, result.size());
    }
}
